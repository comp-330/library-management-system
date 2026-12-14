package ke.ac.kisii.library.enums;

import com.fasterxml.jackson.annotation.JsonValue;

public enum MemberType implements ApiEnum {
    STUDENT("student"),
    STAFF("staff");

    private final String value;

    MemberType(String value) {
        this.value = value;
    }

    @Override
    @JsonValue
    public String getValue() {
        return value;
    }
}