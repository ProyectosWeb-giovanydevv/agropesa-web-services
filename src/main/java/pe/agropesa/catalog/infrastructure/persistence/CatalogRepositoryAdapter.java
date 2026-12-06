package pe.agropesa.catalog.infrastructure.persistence;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import pe.agropesa.catalog.domain.CatalogRepository;
import pe.agropesa.catalog.domain.Grade;
import pe.agropesa.catalog.domain.Product;
import pe.agropesa.catalog.domain.PurchasePrice;
import pe.agropesa.shared.domain.PricePerKg;

/** Persistence adapter (Repository + Data Mapper) of the catalog. */
@Repository
class CatalogRepositoryAdapter implements CatalogRepository {

    private final SpringDataProducts products;
    private final SpringDataGrades grades;
    private final SpringDataPrices prices;

    CatalogRepositoryAdapter(SpringDataProducts products, SpringDataGrades grades, SpringDataPrices prices) {
        this.products = products;
        this.grades = grades;
        this.prices = prices;
    }

    @Override
    public List<Product> products(UUID companyId) {
        return products.findByCompanyIdOrderByCreatedAtAsc(companyId).stream()
                .map(CatalogRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Optional<Product> product(UUID companyId, UUID productId) {
        return products.findByIdAndCompanyId(productId, companyId).map(CatalogRepositoryAdapter::toDomain);
    }

    @Override
    public Product saveProduct(Product product) {
        ProductJpa row = products.findById(product.id()).orElseGet(() -> {
            ProductJpa created = new ProductJpa();
            created.createdAt = LocalDateTime.now();
            return created;
        });
        row.id = product.id();
        row.companyId = product.companyId();
        row.name = product.name();
        row.active = product.active();
        products.save(row);
        return product;
    }

    @Override
    public List<Grade> grades(UUID companyId, UUID productId) {
        return grades.findByCompanyIdAndProductIdOrderBySortOrderAsc(companyId, productId).stream()
                .map(CatalogRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Optional<Grade> grade(UUID companyId, UUID gradeId) {
        return grades.findByIdAndCompanyId(gradeId, companyId).map(CatalogRepositoryAdapter::toDomain);
    }

    @Override
    public boolean existsGradeNamed(UUID companyId, UUID productId, String name, UUID excludeId) {
        return grades.existsName(companyId, productId, name, excludeId);
    }

    @Override
    public Grade saveGrade(Grade grade) {
        GradeJpa row = grades.findById(grade.id()).orElseGet(GradeJpa::new);
        row.id = grade.id();
        row.companyId = grade.companyId();
        row.productId = grade.productId();
        row.name = grade.name();
        row.factoryDestination = grade.factoryDestination();
        row.active = grade.active();
        row.sortOrder = grade.sortOrder();
        grades.save(row);
        return grade;
    }

    @Override
    public Optional<PurchasePrice> price(UUID companyId, UUID priceId) {
        return prices.findById(priceId).filter(p -> p.companyId.equals(companyId))
                .map(CatalogRepositoryAdapter::toDomain);
    }

    @Override
    public PurchasePrice savePrice(PurchasePrice price) {
        PurchasePriceJpa row = prices.findById(price.id()).orElseGet(PurchasePriceJpa::new);
        row.id = price.id();
        row.companyId = price.companyId();
        row.gradeId = price.gradeId();
        row.pricePerKg = price.price().value();
        row.effectiveFrom = price.effectiveFrom();
        row.note = price.note();
        row.recordedAt = price.recordedAt();
        prices.save(row);
        return price;
    }

    @Override
    public Optional<PurchasePrice> currentPrice(UUID companyId, UUID gradeId, LocalDate date) {
        return prices.inForce(companyId, gradeId, date, Limit.of(1)).stream().findFirst()
                .map(CatalogRepositoryAdapter::toDomain);
    }

    @Override
    public List<PurchasePrice> priceHistory(UUID companyId, UUID gradeId) {
        return prices.findByCompanyIdAndGradeIdOrderByEffectiveFromDescRecordedAtDesc(companyId, gradeId).stream()
                .map(CatalogRepositoryAdapter::toDomain).toList();
    }

    private static Product toDomain(ProductJpa row) {
        return Product.restore(row.id, row.companyId, row.name, row.active);
    }

    private static Grade toDomain(GradeJpa row) {
        return Grade.restore(row.id, row.companyId, row.productId, row.name, row.factoryDestination, row.active, row.sortOrder);
    }

    private static PurchasePrice toDomain(PurchasePriceJpa row) {
        return new PurchasePrice(row.id, row.companyId, row.gradeId, PricePerKg.of(row.pricePerKg), row.effectiveFrom,
                row.note, row.recordedAt);
    }
}
