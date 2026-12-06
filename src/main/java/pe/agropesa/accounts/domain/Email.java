package pe.agropesa.accounts.domain;

import java.util.Locale;
import java.util.regex.Pattern;
import pe.agropesa.shared.domain.BusinessRuleException;

/**
 * Value object: email address normalized to lower case.
 *
 * @param value the address
 */
public record Email(String value) {

    private static final Pattern FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** Normalizes and validates the address. */
    public Email {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleException("EMAIL_REQUIRED", "El correo es obligatorio");
        }
        value = value.strip().toLowerCase(Locale.ROOT);
        if (value.length() > 160 || !FORMAT.matcher(value).matches()) {
            throw new BusinessRuleException("INVALID_EMAIL", "El correo no tiene un formato válido");
        }
    }
}
