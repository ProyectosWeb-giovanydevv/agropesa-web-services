package pe.agropesa.inventory.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.RecordStatus;

/** JPA entity of table {@code manual_shrinkage}. */
@Entity
@Table(name = "manual_shrinkage", indexes = @Index(name = "ix_manual_shrinkage_company", columnList = "company_id"))
public class ManualShrinkageJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(name = "grade_id", nullable = false)
    UUID gradeId;
    @Column(name = "grade_name", nullable = false, length = 60)
    String gradeName;
    @Column(name = "recorded_at", nullable = false)
    LocalDateTime recordedAt;
    @Column(nullable = false, precision = 14, scale = 2)
    BigDecimal kilograms;
    @Column(nullable = false, length = 200)
    String reason;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    RecordStatus status;
    @Version
    Long version;

    /** Required by JPA. */
    protected ManualShrinkageJpa() {
    }
}
