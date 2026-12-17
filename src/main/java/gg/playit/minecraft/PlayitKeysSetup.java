package gg.playit.minecraft;

import gg.playit.api.ApiClient;
import gg.playit.api.ApiClientException;
import gg.playit.api.model.ApiFail;
import gg.playit.api.model.ApiSuccess;
import gg.playit.api.model.ApiSuccessNoFail;
import gg.playit.api.model.enums.AccountStatus;
import gg.playit.api.model.enums.AgentLinkStatus;
import gg.playit.api.model.enums.AgentLinkStatusError;
import gg.playit.api.model.request.ReqAgentsLinkStatusV1;
import gg.playit.api.model.response.AgentLinkStatusResponse;
import gg.playit.api.model.response.AgentNotice;
import gg.playit.api.model.response.AgentRunDataV1;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

public class PlayitKeysSetup {
    private static final Logger log = Logger.getLogger(PlayitKeysSetup.class.getName());
    public final AtomicInteger state;
    public static final int STATE_INIT = 1;
    public static final int STATE_MISSING_SECRET = 2;
    public static final int STATE_CHECKING_SECRET = 3;
    public static final int STATE_CREATING_TUNNEL = 4;
    public static final int STATE_WAITING_FOR_APPROVAL = 6;
    public static final int STATE_SHUTDOWN = 0;

    public static final String LINK_CODE_URL = "https://playit.gg/account/agents/link";
    public static final String LINK_INSTRUCTIONS = "get a code at " + LINK_CODE_URL + " and run \"/playit agent link <code>\"";

    private final ApiClient openClient = new ApiClient(null);

    /**
     * @param approvalUrl set when the secret came from a link code that the user has not approved yet. playit
     *                    refuses the secret until then.
     */
    public PlayitKeysSetup(String secretKey, String approvalUrl, AtomicInteger state) {
        keys.secretKey = secretKey;
        this.approvalUrl = secretKey == null ? null : approvalUrl;
        this.state = state;
    }

    private final PlayitKeys keys = new PlayitKeys();
    private volatile String approvalUrl;

    public int getState() {
        return state.get();
    }

    public void shutdown() {
        this.state.set(STATE_SHUTDOWN);
    }

    /** Null once the agent is approved. */
    public String getApprovalUrl() {
        return approvalUrl;
    }

    public PlayitKeys getKeys() {
        return keys;
    }

    public PlayitKeys progress() throws IOException {
        switch (state.get()) {
            case STATE_INIT -> {
                if (keys.secretKey == null) {
                    state.compareAndSet(STATE_INIT, STATE_MISSING_SECRET);
                    return null;
                }

                if (approvalUrl != null) {
                    state.compareAndSet(STATE_INIT, STATE_WAITING_FOR_APPROVAL);
                    return null;
                }

                state.compareAndSet(STATE_INIT, STATE_CHECKING_SECRET);
                log.info("secret key found, checking");
                return null;
            }
            case STATE_WAITING_FOR_APPROVAL -> {
                checkApproval();
                return null;
            }
            case STATE_CHECKING_SECRET -> {
                log.info("check secret");

                var api = new ApiClient(keys.secretKey);
                try {
                    var rundata = api.v1AgentsRundata();
                    if (!(rundata instanceof ApiSuccessNoFail<AgentRunDataV1> success)) {
                        throw new IOException("agents rundata failed: " + rundata);
                    }
                    var data = success.data();

                    keys.isGuest = data.permissions().account_status() == AccountStatus.Guest;
                    keys.isEmailVerified = data.permissions().account_status() != AccountStatus.EmailNotVerified;
                    keys.agentId = data.agent_id();
                    keys.notice = data.notices() != null && !data.notices().isEmpty() ? data.notices().get(0) : null;

                    log.info("secret verified, ready to connect");
                    return keys;
                } catch (ApiClientException e) {
                    if (e.getStatusCode() == 401 || e.getStatusCode() == 400) {
                        /* the secret stays in config.yml, so a playit outage that refused it recovers on the next start */
                        log.warning("playit.gg rejected the secret key, the agent may have been deleted. To link a new agent, " + LINK_INSTRUCTIONS);
                        state.compareAndSet(STATE_CHECKING_SECRET, STATE_MISSING_SECRET);
                        return null;
                    }

                    throw new IOException("API error: " + e.reason(), e);
                }
            }
            default -> {
                return null;
            }
        }
    }

    /** Network failures and playit errors are retried on the next call. */
    private void checkApproval() {
        try {
            var result = openClient.v1AgentsLinkStatus(new ReqAgentsLinkStatusV1(keys.secretKey));
            if (result instanceof ApiSuccess<AgentLinkStatusResponse, ?> success) {
                var status = success.data().status();
                if (status == AgentLinkStatus.Approved) {
                    log.info("agent approved on playit.gg");
                    approvalUrl = null;
                    state.compareAndSet(STATE_WAITING_FOR_APPROVAL, STATE_CHECKING_SECRET);
                } else if (status == AgentLinkStatus.Rejected) {
                    endLink("the agent was rejected on playit.gg");
                } else if (status == AgentLinkStatus.Expired) {
                    endLink("the agent was not approved on playit.gg within 24 hours");
                }
            } else if (result instanceof ApiFail<?, AgentLinkStatusError>) {
                endLink("playit.gg did not find the agent");
            } else {
                log.warning("failed to check the agent's approval on playit.gg: " + result);
            }
        } catch (ApiClientException e) {
            log.warning("failed to check the agent's approval on playit.gg: " + e.reason());
        }
    }

    /** Discards the secret of an agent that will never be approved, so a new link code is needed. */
    private void endLink(String reason) {
        log.warning(reason + ". To link again, " + LINK_INSTRUCTIONS);
        keys.secretKey = null;
        approvalUrl = null;
        state.compareAndSet(STATE_WAITING_FOR_APPROVAL, STATE_MISSING_SECRET);
    }

    public static class PlayitKeys {
        public String secretKey;
        public String agentId;
        public String tunnelAddress;
        public boolean isGuest;
        public boolean isEmailVerified;
        public AgentNotice notice;
    }
}
