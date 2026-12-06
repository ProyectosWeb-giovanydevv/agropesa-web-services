package pe.agropesa.catalog.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;

/** JPA entity of table {@code product}. */
@Entity
@Table(name = "product", indexes = @Index(name = "ix_product_company", columnList = "company_id"))
public class ProductJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(nullable = false, length = 80)
    String name;
    @Column(nullable = false)
    boolean active;
    @Column(name = "created_at", nullable = false)
    LocalDateTime createdAt;
    @Version
    Long version;

    /** Required by JPA. */
    protected ProductJpa() {
    }
}
