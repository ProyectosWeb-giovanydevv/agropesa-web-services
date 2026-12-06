package pe.agropesa.purchases.infrastructure.acl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pe.agropesa.catalog.application.CatalogQueries;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.application.PartnerService.PartnerInfo;
import pe.agropesa.partners.domain.PartnerType;
import pe.agropesa.purchases.application.PurchasePorts;
import pe.agropesa.purchases.application.PurchasePorts.GradeInfo;
import pe.agropesa.purchases.application.PurchasePorts.SupplierRef;

/**
 * Anti-corruption layer of purchases: translates the partners and catalog models into purchase concepts.
 * A partner that is not a SUPPLIER does not exist for purchases.
 */
final class PurchasesAcl {

    private PurchasesAcl() {
    }

    /** Suppliers adapter backed by the partners context. */
    @Component
    static class SuppliersAdapter implements PurchasePorts.Suppliers {

        private final PartnerService partners;

        SuppliersAdapter(PartnerService partners) {
            this.partners = partners;
        }

        @Override
        public Optional<SupplierRef> supplier(UUID companyId, UUID id) {
            return partners.info(companyId, id).filter(p -> p.type() == PartnerType.SUPPLIER)
                    .map(SuppliersAdapter::translate);
        }

        @Override
        public Map<UUID, SupplierRef> suppliers(UUID companyId, Collection<UUID> ids) {
            return partners.infos(companyId, ids).values().stream()
                    .collect(Collectors.toMap(PartnerInfo::id, SuppliersAdapter::translate));
        }

        private static SupplierRef translate(PartnerInfo partner) {
            return new SupplierRef(partner.id(), partner.name(), partner.document(), partner.active());
        }
    }

    /** Catalog adapter backed by the catalog's Open Host Service. */
    @Component
    static class CatalogAdapter implements PurchasePorts.Catalog {

        private final CatalogQueries catalog;

        CatalogAdapter(CatalogQueries catalog) {
            this.catalog = catalog;
        }

        @Override
        public Optional<UUID> defaultProduct(UUID companyId) {
            return catalog.defaultProduct(companyId).map(CatalogQueries.ProductInfo::id);
        }

        @Override
        public boolean productExists(UUID companyId, UUID productId) {
            return catalog.product(companyId, productId).isPresent();
        }

        @Override
        public Optional<GradeInfo> grade(UUID companyId, UUID gradeId) {
            return catalog.grade(companyId, gradeId)
                    .map(g -> new GradeInfo(g.id(), g.productId(), g.name(), g.factoryDestination(), g.active()));
        }

        @Override
        public Optional<BigDecimal> currentPrice(UUID companyId, UUID gradeId, LocalDate date) {
            return catalog.currentPrice(companyId, gradeId, date);
        }
    }
}
