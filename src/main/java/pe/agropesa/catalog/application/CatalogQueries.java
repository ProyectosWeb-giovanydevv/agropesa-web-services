package pe.agropesa.catalog.application;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.catalog.domain.CatalogRepository;
import pe.agropesa.catalog.domain.Grade;
import pe.agropesa.catalog.domain.Product;
import pe.agropesa.catalog.domain.PurchasePrice;

/**
 * Published API (Open Host Service) of the catalog for other contexts. Purchases, sales and reports never see the
 * catalog entities: their anti-corruption layers only consume these records.
 */
@Service
public class CatalogQueries {

    private final CatalogRepository repository;

    /** Creates the service. */
    public CatalogQueries(CatalogRepository repository) {
        this.repository = repository;
    }

    /** Published view of a grade. */
    public record GradeInfo(UUID id, UUID productId, String name, boolean factoryDestination, boolean active, int sortOrder) {

        static GradeInfo from(Grade g) {
            return new GradeInfo(g.id(), g.productId(), g.name(), g.factoryDestination(), g.active(), g.sortOrder());
        }
    }

    /** Published view of a product. */
    public record ProductInfo(UUID id, String name, boolean active) {

        static ProductInfo from(Product p) {
            return new ProductInfo(p.id(), p.name(), p.active());
        }
    }

    /** One point of the price chart. */
    public record PricePoint(LocalDate effectiveFrom, BigDecimal pricePerKg) {
    }

    /** @return the grade, if it belongs to the company */
    @Transactional(readOnly = true)
    public Optional<GradeInfo> grade(UUID companyId, UUID gradeId) {
        return repository.grade(companyId, gradeId).map(GradeInfo::from);
    }

    /** @return the grades of a product */
    @Transactional(readOnly = true)
    public List<GradeInfo> grades(UUID companyId, UUID productId) {
        return repository.grades(companyId, productId).stream().map(GradeInfo::from).toList();
    }

    /** @return the product, if it belongs to the company */
    @Transactional(readOnly = true)
    public Optional<ProductInfo> product(UUID companyId, UUID productId) {
        return repository.product(companyId, productId).map(ProductInfo::from);
    }

    /** @return the first active product, used when the client sends no product id (today, passion fruit) */
    @Transactional(readOnly = true)
    public Optional<ProductInfo> defaultProduct(UUID companyId) {
        return repository.products(companyId).stream().filter(Product::active).findFirst().map(ProductInfo::from);
    }

    /** @return every product of the company */
    @Transactional(readOnly = true)
    public List<ProductInfo> products(UUID companyId) {
        return repository.products(companyId).stream().map(ProductInfo::from).toList();
    }

    /**
     * Price history up to a date, oldest first, one point per effective day.
     *
     * @param limit maximum number of points (the most recent ones are kept)
     * @return the points
     */
    @Transactional(readOnly = true)
    public List<PricePoint> priceHistory(UUID companyId, UUID gradeId, LocalDate until, int limit) {
        Map<LocalDate, PricePoint> byDay = new TreeMap<>();
        // The repository returns newest first: the first entry of each day is the last one recorded that day.
        for (PurchasePrice price : repository.priceHistory(companyId, gradeId)) {
            if (!price.effectiveFrom().isAfter(until)) {
                byDay.putIfAbsent(price.effectiveFrom(), new PricePoint(price.effectiveFrom(), price.price().value()));
            }
        }
        List<PricePoint> all = List.copyOf(byDay.values());
        return all.subList(Math.max(0, all.size() - limit), all.size());
    }

    /** @return the price per kg in force on a date, if any */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> currentPrice(UUID companyId, UUID gradeId, LocalDate date) {
        return repository.currentPrice(companyId, gradeId, date).map(p -> p.price().value());
    }
}
