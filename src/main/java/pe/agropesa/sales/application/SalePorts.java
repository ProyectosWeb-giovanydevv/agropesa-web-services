package pe.agropesa.sales.application;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import pe.agropesa.sales.domain.DestinationType;

/** Outbound ports of the sales context. Their adapters (ACL) translate partners, catalog, purchases and inventory. */
public final class SalePorts {

    private SalePorts() {
    }

    /** A buyer or a factory as seen by sales. */
    public record CustomerRef(UUID id, DestinationType type, String name, String document, boolean active) {
    }

    /** A grade as seen by sales. */
    public record GradeInfo(UUID id, UUID productId, String name, boolean factoryDestination, boolean active) {
    }

    /**
     * A factory lot as seen by sales.
     *
     * @param purchaseLineId purchase line id (lot id)
     * @param purchaseId     purchase id
     * @param purchaseNumber purchase number
     * @param purchaseDate   date and time of the purchase
     * @param supplierId     supplier id
     * @param supplier       supplier name
     * @param gradeId        grade id
     * @param grade          grade name
     * @param kilograms      kilograms bought
     * @param pricePerKg     purchase price
     * @param cost           purchase cost
     */
    public record PurchaseLot(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                              UUID supplierId, String supplier, UUID gradeId, String grade, BigDecimal kilograms,
                              BigDecimal pricePerKg, BigDecimal cost, boolean carryOver) {

        /** Creates a lot that comes from a purchase line. */
        public PurchaseLot(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                           UUID supplierId, String supplier, UUID gradeId, String grade, BigDecimal kilograms,
                           BigDecimal pricePerKg, BigDecimal cost) {
            this(purchaseLineId, purchaseId, purchaseNumber, purchaseDate, supplierId, supplier, gradeId, grade,
                    kilograms, pricePerKg, cost, false);
        }
    }

    /** Access to buyers and factories (partners context). */
    public interface Customers {

        /** @return the buyer or factory; suppliers are not customers */
        Optional<CustomerRef> customer(UUID companyId, UUID id);

        /** @return the customers with those ids, indexed by id */
        Map<UUID, CustomerRef> customers(UUID companyId, Collection<UUID> ids);
    }

    /** Access to products and grades (catalog context). */
    public interface Catalog {

        /** @return the first active product */
        Optional<UUID> defaultProduct(UUID companyId);

        /** @return {@code true} when the product belongs to the company */
        boolean productExists(UUID companyId, UUID productId);

        /** @return the grade, if it belongs to the company */
        Optional<GradeInfo> grade(UUID companyId, UUID gradeId);
    }

    /** Access to factory lots (purchases context). */
    public interface PurchaseLots {

        /**
         * @param onlyLines restrict to these lines, or {@code null} for all
         * @return factory lots of active purchases
         */
        List<PurchaseLot> lots(UUID companyId, UUID productId, Collection<UUID> onlyLines);
    }

    /** Access to stock (inventory context). */
    public interface Stock {

        /** @return kilograms available of a grade */
        BigDecimal available(UUID companyId, UUID gradeId);
    }
}
