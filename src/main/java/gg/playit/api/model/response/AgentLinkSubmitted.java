package gg.playit.api.model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The secret key works once the user approves the agent at approval_url. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentLinkSubmitted(String agent_id, String agent_secret_key, String approval_url) {}
