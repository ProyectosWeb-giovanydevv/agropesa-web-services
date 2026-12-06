package pe.agropesa.sales.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

/** Spring Data repository of {@link SaleJpa}. */
interface SpringDataSales extends JpaRepository<SaleJpa, UUID>, JpaSpecificationExecutor<SaleJpa> {

    /** JPQL constant of a registered (not cancelled) sale. */
    String REGISTERED = "pe.agropesa.shared.domain.RecordStatus.REGISTERED";

    Optional<SaleJpa> findByIdAndCompanyId(UUID id, UUID companyId);

    @Query("select coalesce(max(s.number), 0) from SaleJpa s where s.companyId = :companyId")
    long maxNumber(UUID companyId);

    @Query("select l.purchaseLineId from SaleLotJpa l where l.sale.companyId = :companyId and l.sale.status = " + REGISTERED)
    List<UUID> settledLots(UUID companyId);

    @Query("select l.purchaseLineId from SaleLotJpa l where l.sale.companyId = :companyId and l.sale.status = "
            + REGISTERED + " and l.sale.id <> :excludeSaleId")
    List<UUID> settledLotsExcept(UUID companyId, UUID excludeSaleId);

    @Query("select l.purchaseLineId from SaleLotJpa l where l.sale.companyId = :companyId and l.sale.status = "
            + REGISTERED + " and l.purchaseLineId in :among")
    List<UUID> settledLotsAmong(UUID companyId, Collection<UUID> among);

    @Query("select s.gradeId, sum(s.kilograms) from SaleJpa s where s.companyId = :companyId and s.lotKilograms = 0 "
            + "and s.status = " + REGISTERED + " group by s.gradeId")
    List<Object[]> kilogramsWithoutLots(UUID companyId);

    @Query("select s.gradeId, sum(s.lotKilograms - coalesce(s.carriedOverKilograms, 0)) from SaleJpa s "
            + "where s.companyId = :companyId and s.lotKilograms > 0 and s.status = " + REGISTERED
            + " group by s.gradeId")
    List<Object[]> lotKilograms(UUID companyId);

    @Query("select s from SaleJpa s where s.companyId = :companyId and s.carriedOverKilograms > 0 and s.status = "
            + REGISTERED)
    List<SaleJpa> withCarryover(UUID companyId);
}
