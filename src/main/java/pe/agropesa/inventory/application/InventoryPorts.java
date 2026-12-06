package pe.agropesa.inventory.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Ports of the inventory towards purchases, sales and catalog. */
public final class InventoryPorts {

    private InventoryPorts() {
    }

    /** A grade with its product, as seen by the inventory. */
    public record GradeInfo(UUID id, UUID productId, String product, String name, boolean factoryDestination,
                            boolean active, int sortOrder) {
    }

    /** Kilogram totals coming from purchases and sales. */
    public interface Movements {

        /** @return kilograms bought (active purchases) by grade */
        Map<UUID, BigDecimal> purchasedByGrade(UUID companyId);

        /** @return kilograms sold without lots (active sales) by grade */
        Map<UUID, BigDecimal> soldWithoutLotsByGrade(UUID companyId);

        /** @return purchase kilograms settled by active factory sales, by grade */
        Map<UUID, BigDecimal> settledLotsByGrade(UUID companyId);
    }

    /** Access to grades (catalog context). */
    public interface Grades {

        /** @return every grade of every product */
        List<GradeInfo> all(UUID companyId);

        /** @return the grade, if it belongs to the company */
        Optional<GradeInfo> grade(UUID companyId, UUID gradeId);
    }
}
