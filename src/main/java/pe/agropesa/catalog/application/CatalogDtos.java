package pe.agropesa.catalog.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.catalog.domain.Grade;
import pe.agropesa.catalog.domain.Product;
import pe.agropesa.catalog.domain.PurchasePrice;

/** Output DTOs of the catalog context. */
public final class CatalogDtos {

    private CatalogDtos() {
    }

    /** A product. */
    public record ProductDto(UUID id, String name, boolean active) {

        static ProductDto from(Product p) {
            return new ProductDto(p.id(), p.name(), p.active());
        }
    }

    /** A grade of a product. */
    public record GradeDto(UUID id, UUID productId, String name, boolean factoryDestination, boolean active, int sortOrder) {

        static GradeDto from(Grade g) {
            return new GradeDto(g.id(), g.productId(), g.name(), g.factoryDestination(), g.active(), g.sortOrder());
        }
    }

    /** An entry of the purchase price list. */
    public record PriceDto(UUID id, UUID gradeId, BigDecimal pricePerKg, LocalDate effectiveFrom, String note,
                           LocalDateTime recordedAt) {

        static PriceDto from(PurchasePrice p) {
            return new PriceDto(p.id(), p.gradeId(), p.price().value(), p.effectiveFrom(), p.note(), p.recordedAt());
        }
    }

    /**
     * Row of the Prices screen: each grade with its price in force today ({@code null} when it has none yet).
     */
    public record CurrentPriceDto(GradeDto grade, BigDecimal pricePerKg, LocalDate effectiveFrom) {
    }
}
