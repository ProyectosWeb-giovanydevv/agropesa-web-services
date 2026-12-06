package pe.agropesa.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Port: persistence of {@link ManualShrinkage}. */
public interface ShrinkageRepository {

    /** Inserts or updates a shrinkage. */
    ManualShrinkage save(ManualShrinkage shrinkage);

    /** @return the shrinkage, if it belongs to the company */
    Optional<ManualShrinkage> findById(UUID companyId, UUID id);

    /** @return records in {@code [from, to)}, newest first; {@code null} ends are open */
    List<ManualShrinkage> search(UUID companyId, LocalDateTime from, LocalDateTime to);

    /** @return kilograms of active records grouped by grade */
    Map<UUID, BigDecimal> kilogramsByGrade(UUID companyId);
}
