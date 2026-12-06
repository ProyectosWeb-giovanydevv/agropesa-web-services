package pe.agropesa.partners.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.partners.domain.PartnerType;

/** JPA entity of table {@code partner}. */
@Entity
@Table(name = "partner", indexes = @Index(name = "ix_partner_company_type", columnList = "company_id, type, active"))
public class PartnerJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    PartnerType type;
    @Column(nullable = false, length = 120)
    String name;
    @Column(length = 12)
    String document;
    @Column(length = 30)
    String phone;
    @Column(length = 200)
    String address;
    @Column(length = 500)
    String notes;
    @Column(nullable = false)
    boolean active;
    @Column(name = "created_at", nullable = false)
    LocalDateTime createdAt;
    @Column(name = "deactivated_at")
    LocalDateTime deactivatedAt;
    @Version
    Long version;

    /** Required by JPA. */
    protected PartnerJpa() {
    }
}
