package pe.agropesa.inventory.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.RecordStatus;

/** Aggregate root: a loss recorded by hand (spoiled fruit, theft, discard) so the inventory matches reality. */
public class ManualShrinkage {

    private final UUID id;
    private final UUID companyId;
    private final UUID gradeId;
    private final String gradeName;
    private final LocalDateTime recordedAt;
    private final Kilograms kilograms;
    private final String reason;
    private RecordStatus status;

    private ManualShrinkage(UUID id, UUID companyId, UUID gradeId, String gradeName, LocalDateTime recordedAt,
                            Kilograms kilograms, String reason, RecordStatus status) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        this.gradeId = Guard.notNull(gradeId, "calidad");
        this.gradeName = Guard.text(gradeName, "calidad", 60);
        this.recordedAt = Guard.notNull(recordedAt, "fecha y hora");
        this.kilograms = Guard.notNull(kilograms, "kilos");
        Guard.check(kilograms.isPositive(), "INVALID_WEIGHT", "Los kilos de merma deben ser mayores que cero");
        this.reason = Guard.text(reason, "motivo", 200);
        this.status = Guard.notNull(status, "estado");
    }

    /** @return a new active shrinkage */
    public static ManualShrinkage register(UUID companyId, UUID gradeId, String gradeName, Kilograms kilograms,
                                           String reason, LocalDateTime now) {
        return new ManualShrinkage(UUID.randomUUID(), companyId, gradeId, gradeName, now, kilograms, reason,
                RecordStatus.REGISTERED);
    }

    /** @return a shrinkage read from storage */
    public static ManualShrinkage restore(UUID id, UUID companyId, UUID gradeId, String gradeName,
                                          LocalDateTime recordedAt, Kilograms kilograms, String reason,
                                          RecordStatus status) {
        return new ManualShrinkage(id, companyId, gradeId, gradeName, recordedAt, kilograms, reason, status);
    }

    /** Cancels the shrinkage; its kilograms return to the stock. */
    public void cancel() {
        if (status == RecordStatus.CANCELLED) {
            throw new BusinessRuleException("SHRINKAGE_CANCELLED", "La merma ya estaba anulada");
        }
        status = RecordStatus.CANCELLED;
    }

    /** @return shrinkage id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
    public UUID companyId() {
        return companyId;
    }

    /** @return grade id */
    public UUID gradeId() {
        return gradeId;
    }

    /** @return grade name at the time of the record */
    public String gradeName() {
        return gradeName;
    }

    /** @return date and time of the record */
    public LocalDateTime recordedAt() {
        return recordedAt;
    }

    /** @return kilograms lost */
    public Kilograms kilograms() {
        return kilograms;
    }

    /** @return reason */
    public String reason() {
        return reason;
    }

    /** @return status */
    public RecordStatus status() {
        return status;
    }
}
