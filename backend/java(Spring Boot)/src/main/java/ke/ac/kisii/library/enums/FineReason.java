package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FineReason implements ApiEnum {
    OVERDUE("overdue"),
    DAMAGE("damage");

    private final String value;

    FineReason(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}