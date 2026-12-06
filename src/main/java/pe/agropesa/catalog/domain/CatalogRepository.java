package pe.agropesa.catalog.domain;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: persistence of products, grades and the purchase price list. Every method is scoped to one company. */
public interface CatalogRepository {

    /** @return products ordered by creation */
    List<Product> products(UUID companyId);

    /** @return the product, if it belongs to the company */
    Optional<Product> product(UUID companyId, UUID productId);

    /** Inserts or updates a product. */
    Product saveProduct(Product product);

    /** @return grades of a product ordered by {@code sortOrder} */
    List<Grade> grades(UUID companyId, UUID productId);

    /** @return the grade, if it belongs to the company */
    Optional<Grade> grade(UUID companyId, UUID gradeId);

    /** @return {@code true} when another grade of the product already uses that name (case insensitive) */
    boolean existsGradeNamed(UUID companyId, UUID productId, String name, UUID excludeId);

    /** Inserts or updates a grade. */
    Grade saveGrade(Grade grade);

    /** Inserts or updates a price entry. */
    PurchasePrice savePrice(PurchasePrice price);

    /** @return the price entry, if it belongs to the company */
    Optional<PurchasePrice> price(UUID companyId, UUID priceId);

    /**
     * @return the price in force on a date: the greatest {@code effectiveFrom} not after the date
     *         (and, on a tie, the last one recorded)
     */
    Optional<PurchasePrice> currentPrice(UUID companyId, UUID gradeId, LocalDate date);

    /** @return every price of the grade, newest first */
    List<PurchasePrice> priceHistory(UUID companyId, UUID gradeId);
}
