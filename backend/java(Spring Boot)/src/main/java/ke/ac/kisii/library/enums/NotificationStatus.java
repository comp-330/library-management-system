package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum NotificationStatus implements ApiEnum {
    PENDING("pending"),
    SENT("sent"),
    FAILED("failed");

    private final String value;

    NotificationStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}