package pe.agropesa.inventory.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import pe.agropesa.inventory.domain.ManualShrinkage;
import pe.agropesa.inventory.domain.ShrinkageRepository;
import pe.agropesa.shared.domain.Kilograms;

/** Persistence adapter of {@link ManualShrinkage}. */
@Repository
class ShrinkageRepositoryAdapter implements ShrinkageRepository {

    private final SpringDataShrinkages jpa;

    ShrinkageRepositoryAdapter(SpringDataShrinkages jpa) {
        this.jpa = jpa;
    }

    @Override
    public ManualShrinkage save(ManualShrinkage shrinkage) {
        ManualShrinkageJpa row = jpa.findById(shrinkage.id()).orElseGet(ManualShrinkageJpa::new);
        row.id = shrinkage.id();
        row.companyId = shrinkage.companyId();
        row.gradeId = shrinkage.gradeId();
        row.gradeName = shrinkage.gradeName();
        row.recordedAt = shrinkage.recordedAt();
        row.kilograms = shrinkage.kilograms().value();
        row.reason = shrinkage.reason();
        row.status = shrinkage.status();
        jpa.save(row);
        return shrinkage;
    }

    @Override
    public Optional<ManualShrinkage> findById(UUID companyId, UUID id) {
        return jpa.findByIdAndCompanyId(id, companyId).map(ShrinkageRepositoryAdapter::toDomain);
    }

    @Override
    public List<ManualShrinkage> search(UUID companyId, LocalDateTime from, LocalDateTime to) {
        return jpa.findByCompanyIdOrderByRecordedAtDesc(companyId).stream()
                .filter(row -> from == null || !row.recordedAt.isBefore(from))
                .filter(row -> to == null || row.recordedAt.isBefore(to))
                .map(ShrinkageRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Map<UUID, BigDecimal> kilogramsByGrade(UUID companyId) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        jpa.kilogramsByGrade(companyId).forEach(row -> result.put((UUID) row[0], (BigDecimal) row[1]));
        return result;
    }

    private static ManualShrinkage toDomain(ManualShrinkageJpa row) {
        return ManualShrinkage.restore(row.id, row.companyId, row.gradeId, row.gradeName, row.recordedAt,
                Kilograms.of(row.kilograms), row.reason, row.status);
    }
}
