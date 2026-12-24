package pe.agropesa.accounts.application;

import java.security.SecureRandom;

/** Generates temporary passwords that are hard to guess and easy to dictate: no 0/O or 1/l/I. */
final class TemporaryPassword {

    private static final String LETTERS = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final int GROUPS = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private TemporaryPassword() {
    }

    /** @return three groups such as {@code Kfw7-pXm4-Rtb9}; it always meets the password policy */
    static String generate() {
        StringBuilder password = new StringBuilder();
        for (int group = 0; group < GROUPS; group++) {
            password.append(group == 0 ? "" : "-").append(pick(LETTERS)).append(pick(LETTERS)).append(pick(LETTERS))
                    .append(pick(DIGITS));
        }
        return password.toString();
    }

    private static char pick(String characters) {
        return characters.charAt(RANDOM.nextInt(characters.length()));
    }
}
