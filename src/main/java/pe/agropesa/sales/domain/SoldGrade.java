package pe.agropesa.sales.domain;

import java.util.UUID;
import pe.agropesa.shared.domain.Guard;

/**
 * Copy of the sold grade as it was at the time of the sale.
 *
 * @param id         grade id
 * @param name       grade name
 * @param factoryDestination whether this grade is sold to factories
 */
public record SoldGrade(UUID id, String name, boolean factoryDestination) {

    /** Validates the fields. */
    public SoldGrade {
        Guard.notNull(id, "calidad");
        name = Guard.text(name, "calidad", 60);
    }
}
