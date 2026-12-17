package gg.playit.api.model.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AgentLinkStatus {
    Pending("pending"),
    Approved("approved"),
    Rejected("rejected"),
    /* not approved within 24 hours of the submit */
    Expired("expired");

    private final String value;

    AgentLinkStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
