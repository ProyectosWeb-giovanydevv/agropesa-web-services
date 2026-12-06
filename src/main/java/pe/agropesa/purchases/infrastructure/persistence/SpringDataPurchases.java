package pe.agropesa.purchases.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

/** Spring Data repository of {@link PurchaseJpa}. */
interface SpringDataPurchases extends JpaRepository<PurchaseJpa, UUID>, JpaSpecificationExecutor<PurchaseJpa> {

    Optional<PurchaseJpa> findByIdAndCompanyId(UUID id, UUID companyId);

    @Query("select coalesce(max(p.number), 0) from PurchaseJpa p where p.companyId = :companyId")
    long maxNumber(UUID companyId);

    @Query("select distinct l.purchase from PurchaseLineJpa l where l.purchase.companyId = :companyId and l.id in :lineIds")
    List<PurchaseJpa> findByLines(UUID companyId, Collection<UUID> lineIds);

    @Query("select l.gradeId, sum(l.kilograms) from PurchaseLineJpa l where l.purchase.companyId = :companyId "
            + "and l.purchase.status = pe.agropesa.shared.domain.RecordStatus.REGISTERED group by l.gradeId")
    List<Object[]> kilogramsByGrade(UUID companyId);
}
