package gg.playit.api.model.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AgentLinkStatusError {
    AgentNotFound("AgentNotFound");

    private final String value;

    AgentLinkStatusError(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
