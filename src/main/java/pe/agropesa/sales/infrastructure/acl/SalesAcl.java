package pe.agropesa.sales.infrastructure.acl;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pe.agropesa.catalog.application.CatalogQueries;
import pe.agropesa.inventory.application.InventoryService;
import pe.agropesa.partners.application.PartnerService;
import pe.agropesa.partners.application.PartnerService.PartnerInfo;
import pe.agropesa.purchases.application.PurchaseService;
import pe.agropesa.purchases.domain.SettledLots;
import pe.agropesa.sales.application.SalePorts;
import pe.agropesa.sales.application.SalePorts.CustomerRef;
import pe.agropesa.sales.application.SalePorts.GradeInfo;
import pe.agropesa.sales.application.SalePorts.PurchaseLot;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.sales.domain.SaleRepository;

/**
 * Anti-corruption layer of sales towards partners, catalog, purchases and inventory, plus the reverse port that
 * purchases needs ({@link SettledLots}).
 */
final class SalesAcl {

    private SalesAcl() {
    }

    /** Buyers and factories backed by the partners context. */
    @Component
    static class CustomersAdapter implements SalePorts.Customers {

        private final PartnerService partners;

        CustomersAdapter(PartnerService partners) {
            this.partners = partners;
        }

        @Override
        public Optional<CustomerRef> customer(UUID companyId, UUID id) {
            return partners.info(companyId, id).flatMap(CustomersAdapter::translate);
        }

        @Override
        public Map<UUID, CustomerRef> customers(UUID companyId, Collection<UUID> ids) {
            return partners.infos(companyId, ids).values().stream().map(CustomersAdapter::translate)
                    .flatMap(Optional::stream).collect(Collectors.toMap(CustomerRef::id, customer -> customer));
        }

        /** A supplier is never a sales customer. */
        private static Optional<CustomerRef> translate(PartnerInfo partner) {
            DestinationType type = switch (partner.type()) {
                case BUYER -> DestinationType.BUYER;
                case FACTORY -> DestinationType.FACTORY;
                case SUPPLIER -> null;
            };
            return type == null ? Optional.empty()
                    : Optional.of(new CustomerRef(partner.id(), type, partner.name(), partner.document(),
                    partner.active()));
        }
    }

    /** Catalog adapter backed by the catalog's Open Host Service. */
    @Component
    static class CatalogAdapter implements SalePorts.Catalog {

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
    }

    /** Factory lots backed by the purchases context. */
    @Component
    static class PurchaseLotsAdapter implements SalePorts.PurchaseLots {

        private final PurchaseService purchases;

        PurchaseLotsAdapter(PurchaseService purchases) {
            this.purchases = purchases;
        }

        @Override
        public List<PurchaseLot> lots(UUID companyId, UUID productId, Collection<UUID> onlyLines) {
            return purchases.factoryLots(companyId, productId, onlyLines).stream()
                    .map(lot -> new PurchaseLot(lot.lineId(), lot.purchaseId(), lot.purchaseNumber(),
                            lot.purchaseDate(),
                            lot.supplier() == null ? null : lot.supplier().id(),
                            lot.supplier() == null ? null : lot.supplier().name(),
                            lot.gradeId(), lot.grade(), lot.kilograms(), lot.pricePerKg(), lot.cost()))
                    .toList();
        }
    }

    /** Stock backed by the inventory context. */
    @Component
    static class StockAdapter implements SalePorts.Stock {

        private final InventoryService inventory;

        StockAdapter(InventoryService inventory) {
            this.inventory = inventory;
        }

        @Override
        public BigDecimal available(UUID companyId, UUID gradeId) {
            return inventory.available(companyId, gradeId);
        }
    }

    /** Implements the port purchases needs ("which lots were sold?") without purchases knowing sales. */
    @Component
    static class SettledLotsAdapter implements SettledLots {

        private final SaleRepository sales;

        SettledLotsAdapter(SaleRepository sales) {
            this.sales = sales;
        }

        @Override
        public Set<UUID> settledAmong(UUID companyId, Collection<UUID> lineIds) {
            return sales.settledLots(companyId, lineIds, null);
        }
    }
}
