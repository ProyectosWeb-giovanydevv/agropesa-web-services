package pe.agropesa.purchases.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Outbound ports of the purchases context towards other contexts. Their adapters (ACL) live in infrastructure. */
public final class PurchasePorts {

    private PurchasePorts() {
    }

    /** A supplier as seen by purchases. */
    public record SupplierRef(UUID id, String name, String document, boolean active) {
    }

    /** A grade as seen by purchases. */
    public record GradeInfo(UUID id, UUID productId, String name, boolean factoryDestination, boolean active) {
    }

    /** Access to suppliers (partners context). */
    public interface Suppliers {

        /** @return the supplier, if it exists and is a supplier */
        Optional<SupplierRef> supplier(UUID companyId, UUID id);

        /** @return the suppliers with those ids, indexed by id */
        Map<UUID, SupplierRef> suppliers(UUID companyId, Collection<UUID> ids);
    }

    /** Access to products, grades and prices (catalog context). */
    public interface Catalog {

        /** @return the first active product */
        Optional<UUID> defaultProduct(UUID companyId);

        /** @return {@code true} when the product belongs to the company */
        boolean productExists(UUID companyId, UUID productId);

        /** @return the grade, if it belongs to the company */
        Optional<GradeInfo> grade(UUID companyId, UUID gradeId);

        /** @return the price per kg in force on a date */
        Optional<BigDecimal> currentPrice(UUID companyId, UUID gradeId, LocalDate date);
    }
}
