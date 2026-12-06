package pe.agropesa.purchases.domain;

import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;

/**
 * One weighing on the scale, for example "weighing 3: 102.5 kg in 5 crates". Value object inside a purchase line.
 *
 * @param number         position inside the line, starting at 1
 * @param kilograms      weight, greater than zero
 * @param containerCount number of containers weighed (0 to 1000)
 * @param containerType  box or crate
 */
public record Weighing(int number, Kilograms kilograms, int containerCount, ContainerType containerType) {

    /** Maximum containers in one weighing. */
    public static final int MAX_CONTAINERS = 1000;

    /** Validates the weighing. */
    public Weighing {
        Guard.check(number >= 1, "INVALID_WEIGHING_NUMBER", "El número de pesa debe empezar en 1");
        Guard.notNull(kilograms, "kilos");
        Guard.check(kilograms.isPositive(), "INVALID_WEIGHING_WEIGHT",
                "La pesa " + number + " debe tener kilos mayores que cero");
        Guard.check(containerCount >= 0 && containerCount <= MAX_CONTAINERS, "INVALID_CONTAINER_COUNT",
                "La cantidad de envases de la pesa " + number + " no es válida");
        Guard.notNull(containerType, "tipo de envase");
    }

    Weighing renumber(int newNumber) {
        return new Weighing(newNumber, kilograms, containerCount, containerType);
    }
}
