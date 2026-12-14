package ke.ac.kisii.library.config;

import ke.ac.kisii.library.enums.ApiEnum;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;

/**
 * Lets query and path parameters use the contract's lowercase enum values,
 * for example GET /loans?status=overdue. Matching is case-insensitive.
 * JSON bodies are handled by @JsonValue on each enum.
 */
public class ApiEnumConverterFactory implements ConverterFactory<String, ApiEnum> {

    @Override
    public <T extends ApiEnum> Converter<String, T> getConverter(Class<T> targetType) {
        return new StringToApiEnumConverter<>(targetType);
    }

    private static final class StringToApiEnumConverter<T extends ApiEnum> implements Converter<String, T> {

        private final Class<T> enumType;

        private StringToApiEnumConverter(Class<T> enumType) {
            this.enumType = enumType;
        }

        @Override
        public T convert(String source) {
            String candidate = source.trim();
            if (candidate.isEmpty()) {
                return null;
            }
            for (T constant : enumType.getEnumConstants()) {
                if (constant.getValue().equalsIgnoreCase(candidate)) {
                    return constant;
                }
            }
            throw new IllegalArgumentException(
                    "'" + source + "' is not a valid " + enumType.getSimpleName());
        }
    }
}