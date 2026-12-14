package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ReservationStatus implements ApiEnum {
    WAITING("waiting"),
    READY("ready"),
    FULFILLED("fulfilled"),
    CANCELLED("cancelled");

    private final String value;

    ReservationStatus(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}