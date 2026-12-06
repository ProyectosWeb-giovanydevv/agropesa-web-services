package pe.agropesa.catalog.infrastructure.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Spring Data repository of {@link ProductJpa}. */
interface SpringDataProducts extends JpaRepository<ProductJpa, UUID> {

    List<ProductJpa> findByCompanyIdOrderByCreatedAtAsc(UUID companyId);

    Optional<ProductJpa> findByIdAndCompanyId(UUID id, UUID companyId);
}

/** Spring Data repository of {@link GradeJpa}. */
interface SpringDataGrades extends JpaRepository<GradeJpa, UUID> {

    List<GradeJpa> findByCompanyIdAndProductIdOrderBySortOrderAsc(UUID companyId, UUID productId);

    Optional<GradeJpa> findByIdAndCompanyId(UUID id, UUID companyId);

    @Query("select count(g) > 0 from GradeJpa g where g.companyId = :companyId and g.productId = :productId "
            + "and lower(g.name) = lower(:name) and (:excludeId is null or g.id <> :excludeId)")
    boolean existsName(UUID companyId, UUID productId, String name, UUID excludeId);
}

/** Spring Data repository of {@link PurchasePriceJpa}. */
interface SpringDataPrices extends JpaRepository<PurchasePriceJpa, UUID> {

    @Query("select p from PurchasePriceJpa p where p.companyId = :companyId and p.gradeId = :gradeId "
            + "and p.effectiveFrom <= :date order by p.effectiveFrom desc, p.recordedAt desc")
    List<PurchasePriceJpa> inForce(UUID companyId, UUID gradeId, LocalDate date, Limit limit);

    List<PurchasePriceJpa> findByCompanyIdAndGradeIdOrderByEffectiveFromDescRecordedAtDesc(UUID companyId,
                                                                                           UUID gradeId);
}
