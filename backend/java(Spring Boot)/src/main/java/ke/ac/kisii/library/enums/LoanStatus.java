package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum LoanStatus implements ApiEnum {
    ACTIVE("active"),
    RETURNED("returned"),
    OVERDUE("overdue");

    private final String value;

    LoanStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}