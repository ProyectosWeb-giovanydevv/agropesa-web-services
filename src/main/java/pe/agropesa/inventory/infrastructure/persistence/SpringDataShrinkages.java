package pe.agropesa.inventory.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Spring Data repository of {@link ManualShrinkageJpa}. */
interface SpringDataShrinkages extends JpaRepository<ManualShrinkageJpa, UUID> {

    Optional<ManualShrinkageJpa> findByIdAndCompanyId(UUID id, UUID companyId);

    List<ManualShrinkageJpa> findByCompanyIdOrderByRecordedAtDesc(UUID companyId);

    @Query("select s.gradeId, sum(s.kilograms) from ManualShrinkageJpa s where s.companyId = :companyId "
            + "and s.status = pe.agropesa.shared.domain.RecordStatus.REGISTERED group by s.gradeId")
    List<Object[]> kilogramsByGrade(UUID companyId);
}
