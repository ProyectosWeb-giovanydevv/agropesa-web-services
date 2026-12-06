package pe.agropesa.catalog.application;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.domain.CompanyRegistered;
import pe.agropesa.catalog.application.CatalogDtos.CurrentPriceDto;
import pe.agropesa.catalog.application.CatalogDtos.GradeDto;
import pe.agropesa.catalog.application.CatalogDtos.PriceDto;
import pe.agropesa.catalog.application.CatalogDtos.ProductDto;
import pe.agropesa.catalog.domain.CatalogRepository;
import pe.agropesa.catalog.domain.Grade;
import pe.agropesa.catalog.domain.Product;
import pe.agropesa.catalog.domain.PurchasePrice;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.NotFoundException;
import pe.agropesa.shared.domain.PricePerKg;

/** Use cases of products, grades and the purchase price list. */
@Service
public class CatalogService {

    /** Product created for every new company. */
    public static final String DEFAULT_PRODUCT = "Maracuyá";
    /** First-grade fruit, sold to buyers. */
    public static final String FIRST_GRADE = "Primera";
    /** Factory-grade fruit, sold to factories. */
    public static final String FACTORY_GRADE = "Fábrica";

    private final CatalogRepository repository;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service with its ports. */
    public CatalogService(CatalogRepository repository, CurrentUser currentUser, Clock clock) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /**
     * Observer of {@link CompanyRegistered}: leaves the new company ready with passion fruit and its two grades.
     *
     * @param event the event
     */
    @EventListener
    @Transactional
    public void onCompanyRegistered(CompanyRegistered event) {
        Product passionFruit = repository.saveProduct(Product.create(event.companyId(), DEFAULT_PRODUCT));
        repository.saveGrade(Grade.create(event.companyId(), passionFruit.id(), FIRST_GRADE, false, 1));
        repository.saveGrade(Grade.create(event.companyId(), passionFruit.id(), FACTORY_GRADE, true, 2));
    }

    /** @return products of the current company */
    @Transactional(readOnly = true)
    public List<ProductDto> products() {
        return repository.products(currentUser.companyId()).stream().map(ProductDto::from).toList();
    }

    /** @return the new product */
    @Transactional
    public ProductDto createProduct(String name) {
        UUID companyId = currentUser.companyId();
        String trimmed = Guard.text(name, "nombre", Product.NAME_MAX);
        if (repository.products(companyId).stream().anyMatch(p -> p.name().equalsIgnoreCase(trimmed))) {
            throw new ConflictException("DUPLICATE_PRODUCT", "Ya existe un producto con ese nombre");
        }
        return ProductDto.from(repository.saveProduct(Product.create(companyId, trimmed)));
    }

    /** @return the updated product */
    @Transactional
    public ProductDto updateProduct(UUID id, String name, boolean active) {
        Product product = product(id);
        product.rename(name);
        product.setActive(active);
        return ProductDto.from(repository.saveProduct(product));
    }

    /** @return grades of a product ordered by position and name */
    @Transactional(readOnly = true)
    public List<GradeDto> grades(UUID productId) {
        product(productId);
        return repository.grades(currentUser.companyId(), productId).stream()
                .sorted(Comparator.comparingInt(Grade::sortOrder).thenComparing(Grade::name))
                .map(GradeDto::from).toList();
    }

    /**
     * @param sortOrder position; {@code null} puts it last
     * @return the new grade
     */
    @Transactional
    public GradeDto createGrade(UUID productId, String name, boolean factoryDestination, Integer sortOrder) {
        UUID companyId = currentUser.companyId();
        product(productId);
        checkGradeNameIsFree(productId, name, null);
        int position = sortOrder != null ? sortOrder : repository.grades(companyId, productId).size() + 1;
        return GradeDto.from(repository.saveGrade(Grade.create(companyId, productId, name, factoryDestination, position)));
    }

    /** @return the updated grade */
    @Transactional
    public GradeDto updateGrade(UUID gradeId, String name, boolean factoryDestination, int sortOrder, boolean active) {
        Grade grade = grade(gradeId);
        checkGradeNameIsFree(grade.productId(), name, gradeId);
        grade.update(name, factoryDestination, sortOrder);
        grade.setActive(active);
        return GradeDto.from(repository.saveGrade(grade));
    }

    /** @return active grades of the product with the price in force today */
    @Transactional(readOnly = true)
    public List<CurrentPriceDto> currentPrices(UUID productId) {
        LocalDate today = LocalDate.now(clock);
        return grades(productId).stream()
                .filter(GradeDto::active)
                .map(grade -> {
                    Optional<PurchasePrice> price = repository.currentPrice(currentUser.companyId(), grade.id(), today);
                    return new CurrentPriceDto(grade, price.map(p -> p.price().value()).orElse(null),
                            price.map(PurchasePrice::effectiveFrom).orElse(null));
                }).toList();
    }

    /**
     * Adds a new price; the previous one stays in the history.
     *
     * @param effectiveFrom first day; {@code null} means today
     * @return the new price
     */
    @Transactional
    public PriceDto registerPrice(UUID gradeId, BigDecimal pricePerKg, LocalDate effectiveFrom, String note) {
        grade(gradeId);
        LocalDate from = effectiveFrom != null ? effectiveFrom : LocalDate.now(clock);
        PurchasePrice price = PurchasePrice.create(currentUser.companyId(), gradeId, PricePerKg.of(pricePerKg), from,
                note, LocalDateTime.now(clock));
        return PriceDto.from(repository.savePrice(price));
    }

    /**
     * Fixes a mistyped price.
     *
     * @param effectiveFrom new first day; {@code null} keeps the current one
     * @return the corrected price
     */
    @Transactional
    public PriceDto correctPrice(UUID priceId, BigDecimal pricePerKg, LocalDate effectiveFrom, String note) {
        PurchasePrice current = repository.price(currentUser.companyId(), priceId)
                .orElseThrow(() -> new NotFoundException("PRICE", "el precio", priceId));
        PurchasePrice corrected = current.correct(PricePerKg.of(pricePerKg),
                effectiveFrom != null ? effectiveFrom : current.effectiveFrom(), note);
        return PriceDto.from(repository.savePrice(corrected));
    }

    /** @return every price of the grade, newest first */
    @Transactional(readOnly = true)
    public List<PriceDto> priceHistory(UUID gradeId) {
        grade(gradeId);
        return repository.priceHistory(currentUser.companyId(), gradeId).stream().map(PriceDto::from).toList();
    }

    private void checkGradeNameIsFree(UUID productId, String name, UUID excludeId) {
        String trimmed = Guard.text(name, "nombre", Grade.NAME_MAX);
        if (repository.existsGradeNamed(currentUser.companyId(), productId, trimmed, excludeId)) {
            throw new ConflictException("DUPLICATE_GRADE", "Ya existe una calidad con ese nombre");
        }
    }

    private Product product(UUID id) {
        return repository.product(currentUser.companyId(), id)
                .orElseThrow(() -> new NotFoundException("PRODUCT", "el producto", id));
    }

    private Grade grade(UUID id) {
        return repository.grade(currentUser.companyId(), id)
                .orElseThrow(() -> new NotFoundException("GRADE", "la calidad", id));
    }
}
