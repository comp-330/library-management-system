package ke.ac.kisii.library.enums;

/**
 * An enum whose wire value is the lowercase string used in the OpenAPI contract
 * (for example "member", "active", "unpaid"). Implemented by every API enum.
 */
public interface ApiEnum {

    String getValue();
}