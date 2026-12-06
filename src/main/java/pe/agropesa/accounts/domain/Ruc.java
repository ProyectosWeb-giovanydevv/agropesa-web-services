package pe.agropesa.accounts.domain;

import java.util.Set;
import pe.agropesa.shared.domain.BusinessRuleException;

/**
 * Value object: Peruvian taxpayer number (RUC). 11 digits, a valid taxpayer prefix and a valid check digit
 * according to SUNAT.
 *
 * @param number the 11 digits
 */
public record Ruc(String number) {

    private static final int[] WEIGHTS = {5, 4, 3, 2, 7, 6, 5, 4, 3, 2};
    private static final Set<String> PREFIXES = Set.of("10", "15", "16", "17", "20");

    /** Validates length, prefix and check digit. */
    public Ruc {
        if (number == null || !number.strip().matches("\\d{11}")) {
            throw new BusinessRuleException("INVALID_RUC", "El RUC debe tener 11 dígitos");
        }
        number = number.strip();
        if (!PREFIXES.contains(number.substring(0, 2))) {
            throw new BusinessRuleException("INVALID_RUC", "El RUC debe empezar con 10, 15, 16, 17 o 20");
        }
        if (checkDigit(number) != number.charAt(10) - '0') {
            throw new BusinessRuleException("INVALID_RUC", "El dígito verificador del RUC no es válido");
        }
    }

    /**
     * The RUC is optional in the whole system.
     *
     * @param number typed number, possibly blank
     * @return the RUC, or {@code null} when nothing was typed
     */
    public static Ruc optional(String number) {
        return number == null || number.isBlank() ? null : new Ruc(number);
    }

    /**
     * SUNAT modulo-11 algorithm.
     *
     * @param number RUC whose first 10 digits are used
     * @return the expected check digit
     */
    static int checkDigit(String number) {
        int sum = 0;
        for (int i = 0; i < 10; i++) {
            sum += (number.charAt(i) - '0') * WEIGHTS[i];
        }
        int result = 11 - (sum % 11);
        return result == 10 ? 0 : result == 11 ? 1 : result;
    }
}
