package pe.agropesa.accounts.domain;

import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;

/** Strength rules shared by every password chosen by a person. */
public final class PasswordPolicy {

    /** Minimum password length. */
    public static final int MIN = 8;
    /** Maximum password length. */
    public static final int MAX = 100;

    private PasswordPolicy() {
    }

    /**
     * @param password password to check
     * @throws BusinessRuleException with code {@code WEAK_PASSWORD} when it does not meet the rules
     */
    public static void check(String password) {
        Guard.check(password != null && password.length() >= MIN && password.length() <= MAX,
                "WEAK_PASSWORD", "La contraseña debe tener entre 8 y 100 caracteres");
        Guard.check(password.chars().anyMatch(Character::isLetter) && password.chars().anyMatch(Character::isDigit),
                "WEAK_PASSWORD", "La contraseña debe tener al menos una letra y un número");
    }
}
