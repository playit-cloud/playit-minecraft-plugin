package gg.playit.api.model.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import gg.playit.api.model.enums.AgentLinkStatus;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgentLinkStatusResponse(AgentLinkStatus status) {}
