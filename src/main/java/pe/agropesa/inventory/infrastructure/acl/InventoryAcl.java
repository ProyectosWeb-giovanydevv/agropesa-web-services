package pe.agropesa.inventory.infrastructure.acl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import pe.agropesa.catalog.application.CatalogQueries;
import pe.agropesa.inventory.application.InventoryPorts;
import pe.agropesa.inventory.application.InventoryPorts.GradeInfo;
import pe.agropesa.purchases.domain.PurchaseRepository;
import pe.agropesa.sales.domain.SaleRepository;

/** Anti-corruption layer of the inventory: reads purchase and sale totals and translates the catalog. */
final class InventoryAcl {

    private InventoryAcl() {
    }

    /** Movements backed by the purchases and sales repositories. */
    @Component
    static class MovementsAdapter implements InventoryPorts.Movements {

        private final PurchaseRepository purchases;
        private final SaleRepository sales;

        MovementsAdapter(PurchaseRepository purchases, SaleRepository sales) {
            this.purchases = purchases;
            this.sales = sales;
        }

        @Override
        public Map<UUID, BigDecimal> purchasedByGrade(UUID companyId) {
            return purchases.kilogramsByGrade(companyId);
        }

        @Override
        public Map<UUID, BigDecimal> soldWithoutLotsByGrade(UUID companyId) {
            return sales.kilogramsSoldWithoutLotsByGrade(companyId);
        }

        @Override
        public Map<UUID, BigDecimal> settledLotsByGrade(UUID companyId) {
            return sales.settledLotKilogramsByGrade(companyId);
        }
    }

    /** Grades backed by the catalog's Open Host Service. */
    @Component
    static class GradesAdapter implements InventoryPorts.Grades {

        private final CatalogQueries catalog;

        GradesAdapter(CatalogQueries catalog) {
            this.catalog = catalog;
        }

        @Override
        public List<GradeInfo> all(UUID companyId) {
            List<GradeInfo> result = new ArrayList<>();
            for (CatalogQueries.ProductInfo product : catalog.products(companyId)) {
                catalog.grades(companyId, product.id()).forEach(grade -> result.add(new GradeInfo(grade.id(),
                        product.id(), product.name(), grade.name(), grade.factoryDestination(), grade.active(),
                        grade.sortOrder())));
            }
            return result;
        }

        @Override
        public Optional<GradeInfo> grade(UUID companyId, UUID gradeId) {
            return catalog.grade(companyId, gradeId).flatMap(grade -> catalog.product(companyId, grade.productId())
                    .map(product -> new GradeInfo(grade.id(), product.id(), product.name(), grade.name(),
                            grade.factoryDestination(), grade.active(), grade.sortOrder())));
        }
    }
}
