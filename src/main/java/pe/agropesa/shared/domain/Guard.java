package pe.agropesa.shared.domain;

/** Invariant guards for the domain model. Framework-free on purpose. */
public final class Guard {

    private Guard() {
    }

    /**
     * Ensures a value is present.
     *
     * @param value value to check
     * @param field field name shown in the error message
     * @param <T>   value type
     * @return the same value
     * @throws BusinessRuleException with code {@code REQUIRED_FIELD} when the value is null
     */
    public static <T> T notNull(T value, String field) {
        if (value == null) {
            throw new BusinessRuleException("REQUIRED_FIELD", "El campo '" + field + "' es obligatorio");
        }
        return value;
    }

    /**
     * Ensures a text is present and not longer than {@code max} characters.
     *
     * @param value text to check
     * @param field field name shown in the error message
     * @param max   maximum length
     * @return the trimmed text
     */
    public static String text(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException("REQUIRED_FIELD", "El campo '" + field + "' es obligatorio");
        }
        String trimmed = value.strip();
        if (trimmed.length() > max) {
            throw new BusinessRuleException("FIELD_TOO_LONG",
                    "El campo '" + field + "' admite como máximo " + max + " caracteres");
        }
        return trimmed;
    }

    /**
     * Same as {@link #text(String, String, int)} but returns {@code null} for a blank value.
     *
     * @param value text to check
     * @param field field name shown in the error message
     * @param max   maximum length
     * @return the trimmed text or {@code null}
     */
    public static String optionalText(String value, String field, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return text(value, field, max);
    }

    /**
     * Ensures a condition holds.
     *
     * @param condition condition that must be true
     * @param code      error code when it is false
     * @param message   message for the end user
     */
    public static void check(boolean condition, String code, String message) {
        if (!condition) {
            throw new BusinessRuleException(code, message);
        }
    }
}
