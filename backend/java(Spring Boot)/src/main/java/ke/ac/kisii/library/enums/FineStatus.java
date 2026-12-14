package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum FineStatus implements ApiEnum {
    UNPAID("unpaid"),
    PAID("paid");

    private final String value;

    FineStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}