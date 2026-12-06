package pe.agropesa.catalog.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

/** JPA entity of table {@code grade}. */
@Entity
@Table(name = "grade", indexes = @Index(name = "ix_grade_product", columnList = "company_id, product_id"))
public class GradeJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(name = "product_id", nullable = false)
    UUID productId;
    @Column(nullable = false, length = 60)
    String name;
    @Column(name = "factory_destination", nullable = false)
    boolean factoryDestination;
    @Column(nullable = false)
    boolean active;
    @Column(name = "sort_order", nullable = false)
    int sortOrder;
    @Version
    Long version;

    /** Required by JPA. */
    protected GradeJpa() {
    }
}
