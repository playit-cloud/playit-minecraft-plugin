package gg.playit.api.model.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FieldControl {
    UserControlled("user_controlled"),
    UserShared("user_shared"),
    UserReadonly("user_readonly"),
    Hidden("hidden");

    private final String value;

    FieldControl(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }
}
