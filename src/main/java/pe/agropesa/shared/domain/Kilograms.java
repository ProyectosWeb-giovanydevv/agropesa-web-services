package pe.agropesa.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Value object: a weight in kilograms with 2 decimals. Never negative.
 *
 * @param value weight in kilograms
 */
public record Kilograms(BigDecimal value) implements Comparable<Kilograms> {

    /** Upper bound that protects against typing mistakes. */
    public static final BigDecimal MAX = new BigDecimal("1000000");
    /** Zero kilograms. */
    public static final Kilograms ZERO = new Kilograms(BigDecimal.ZERO);

    /** Normalizes the scale and validates the range. */
    public Kilograms {
        Guard.notNull(value, "kilos");
        value = value.setScale(2, RoundingMode.HALF_UP);
        Guard.check(value.signum() >= 0, "NEGATIVE_WEIGHT", "Los kilos no pueden ser negativos");
        Guard.check(value.compareTo(MAX) <= 0, "WEIGHT_TOO_HIGH", "Los kilos superan el máximo permitido");
    }

    /**
     * @param value weight in kilograms
     * @return a new instance
     */
    public static Kilograms of(BigDecimal value) {
        return new Kilograms(value);
    }

    /**
     * @param value weight in kilograms as text, for example {@code "12.5"}
     * @return a new instance
     */
    public static Kilograms of(String value) {
        return new Kilograms(new BigDecimal(value));
    }

    /**
     * Creates a weight that must be greater than zero.
     *
     * @param value weight in kilograms
     * @param field field name shown in the error message
     * @return a new instance
     */
    public static Kilograms positive(BigDecimal value, String field) {
        Kilograms kilograms = new Kilograms(Guard.notNull(value, field));
        Guard.check(kilograms.isPositive(), "INVALID_WEIGHT", "El campo '" + field + "' debe ser mayor que cero");
        return kilograms;
    }

    /**
     * @param other weight to add
     * @return the sum of both weights
     */
    public Kilograms plus(Kilograms other) {
        return new Kilograms(value.add(other.value));
    }

    /** @return {@code true} when the weight is greater than zero */
    public boolean isPositive() {
        return value.signum() > 0;
    }

    @Override
    public int compareTo(Kilograms other) {
        return value.compareTo(other.value);
    }
}
