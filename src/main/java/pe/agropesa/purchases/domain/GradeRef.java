package pe.agropesa.purchases.domain;

import java.util.UUID;
import pe.agropesa.shared.domain.Guard;

/**
 * How the purchases context sees a catalog grade. A copy of the name is stored so the purchase stays readable even
 * if the grade is renamed later (traceability).
 *
 * @param id         grade id
 * @param name       grade name at the time of the purchase
 * @param factoryDestination whether the fruit goes to factories (then the line is a factory lot)
 */
public record GradeRef(UUID id, String name, boolean factoryDestination) {

    /** Validates the fields. */
    public GradeRef {
        Guard.notNull(id, "calidad");
        name = Guard.text(name, "calidad", 60);
    }
}
