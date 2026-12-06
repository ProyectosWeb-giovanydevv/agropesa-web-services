package pe.agropesa.sales.domain;

import pe.agropesa.shared.domain.ContainerType;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;

/**
 * Optional weighing of a sale (when "register weighings separately" is checked).
 *
 * @param number         position, starting at 1
 * @param kilograms      weight, greater than zero
 * @param containerCount number of containers (0 to 1000)
 * @param containerType  box or crate
 */
public record SaleWeighing(int number, Kilograms kilograms, int containerCount, ContainerType containerType) {

    /** Validates the weighing. */
    public SaleWeighing {
        Guard.check(number >= 1, "INVALID_WEIGHING_NUMBER", "El número de pesa debe empezar en 1");
        Guard.notNull(kilograms, "kilos");
        Guard.check(kilograms.isPositive(), "INVALID_WEIGHING_WEIGHT",
                "La pesa " + number + " debe tener kilos mayores que cero");
        Guard.check(containerCount >= 0 && containerCount <= 1000, "INVALID_CONTAINER_COUNT",
                "La cantidad de envases de la pesa " + number + " no es válida");
        Guard.notNull(containerType, "tipo de envase");
    }
}
