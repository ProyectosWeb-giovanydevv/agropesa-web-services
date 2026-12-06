package pe.agropesa.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value object: an amount in Peruvian soles (PEN) with 2 decimals. Never negative.
 *
 * @param amount amount in soles
 */
public record Money(BigDecimal amount) {

    /** Zero soles. */
    public static final Money ZERO = new Money(BigDecimal.ZERO);

    /** Normalizes the scale and validates the sign. */
    public Money {
        Guard.notNull(amount, "monto");
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        Guard.check(amount.signum() >= 0, "NEGATIVE_AMOUNT", "El monto no puede ser negativo");
    }

    /**
     * @param amount amount in soles
     * @return a new instance
     */
    public static Money of(BigDecimal amount) {
        return new Money(amount);
    }

    /**
     * @param other amount to add
     * @return the sum of both amounts
     */
    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }
}
