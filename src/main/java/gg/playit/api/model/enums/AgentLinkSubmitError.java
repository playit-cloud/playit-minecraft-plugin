package gg.playit.api.model.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AgentLinkSubmitError {
    CodeNotFound("CodeNotFound"),
    CodeExpired("CodeExpired"),
    CodeAlreadyUsed("CodeAlreadyUsed"),
    AgentVersionNotFound("AgentVersionNotFound");

    private final String value;

    AgentLinkSubmitError(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
