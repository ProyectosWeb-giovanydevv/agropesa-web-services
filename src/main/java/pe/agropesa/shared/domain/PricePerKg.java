package pe.agropesa.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value object: price in soles per kilogram, up to 4 decimals and greater than zero.
 *
 * @param value price per kilogram
 */
public record PricePerKg(BigDecimal value) {

    /** Upper bound that protects against typing mistakes. */
    public static final BigDecimal MAX = new BigDecimal("10000");

    /** Normalizes the scale and validates the range. */
    public PricePerKg {
        Guard.notNull(value, "precioPorKg");
        value = value.setScale(4, RoundingMode.HALF_UP);
        Guard.check(value.signum() > 0, "INVALID_PRICE", "El precio por kg debe ser mayor que cero");
        Guard.check(value.compareTo(MAX) <= 0, "PRICE_TOO_HIGH", "El precio por kg supera el máximo permitido");
    }

    /**
     * @param value price per kilogram
     * @return a new instance
     */
    public static PricePerKg of(BigDecimal value) {
        return new PricePerKg(value);
    }

    /**
     * Money pattern: the amount calculation lives in the value object, not in the services.
     *
     * @param kilograms weight to price
     * @return {@code kilograms × price}, rounded to cents
     */
    public Money times(Kilograms kilograms) {
        return Money.of(value.multiply(kilograms.value()));
    }
}
