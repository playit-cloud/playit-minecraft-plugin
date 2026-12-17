package gg.playit.api.model.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import gg.playit.api.model.enums.Platform;
import jakarta.validation.constraints.NotNull;

/** playit registers the agent at agent_details, so it must be a published plugin version. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReqAgentsLinkSubmitV1(@NotNull String code, @NotNull AgentVersion agent_details, @NotNull Platform platform) {}
