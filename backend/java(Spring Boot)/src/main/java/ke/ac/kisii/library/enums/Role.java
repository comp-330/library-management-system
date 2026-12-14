package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Role implements ApiEnum {
    MEMBER("member"),
    LIBRARIAN("librarian");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}