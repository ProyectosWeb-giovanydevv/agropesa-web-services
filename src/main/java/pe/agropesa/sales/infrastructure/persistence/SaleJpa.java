package pe.agropesa.sales.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import pe.agropesa.sales.domain.DestinationType;
import pe.agropesa.shared.domain.RecordStatus;

/** JPA entity of table {@code sale}. */
@Entity
@Table(name = "sale",
        uniqueConstraints = @UniqueConstraint(name = "uk_sale_number", columnNames = {"company_id", "number"}),
        indexes = @Index(name = "ix_sale_date", columnList = "company_id, sold_at"))
public class SaleJpa {
    @Id
    UUID id;
    @Column(name = "company_id", nullable = false)
    UUID companyId;
    @Column(nullable = false)
    long number;
    @Column(name = "customer_id", nullable = false)
    UUID customerId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    DestinationType destination;
    @Column(name = "product_id", nullable = false)
    UUID productId;
    @Column(name = "grade_id", nullable = false)
    UUID gradeId;
    @Column(name = "grade_name", nullable = false, length = 60)
    String gradeName;
    @Column(name = "factory_destination", nullable = false)
    boolean factoryDestination;
    @Column(name = "sold_at", nullable = false)
    LocalDateTime soldAt;
    @Column(name = "price_per_kg", nullable = false, precision = 12, scale = 4)
    BigDecimal pricePerKg;
    @Column(nullable = false, precision = 14, scale = 2)
    BigDecimal kilograms;
    @Column(name = "total_amount", nullable = false, precision = 14, scale = 2)
    BigDecimal totalAmount;
    @Column(name = "lot_kilograms", nullable = false, precision = 14, scale = 2)
    BigDecimal lotKilograms;
    @Column(name = "shrinkage_kilograms", nullable = false, precision = 14, scale = 2)
    BigDecimal shrinkageKilograms;
    /** Nullable so that Hibernate can add the column to existing tables; {@code null} means 0. */
    @Column(name = "carried_over_kilograms", precision = 14, scale = 2)
    BigDecimal carriedOverKilograms;
    @Column(name = "carried_over_cost", precision = 14, scale = 2)
    BigDecimal carriedOverCost;
    @Column(length = 500)
    String notes;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    RecordStatus status;
    @Column(name = "cancelled_at")
    LocalDateTime cancelledAt;
    @Column(name = "cancellation_reason", length = 200)
    String cancellationReason;
    @Version
    Long version;
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number asc")
    List<SaleWeighingJpa> weighings = new ArrayList<>();
    @OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("purchaseDate asc")
    List<SaleLotJpa> lots = new ArrayList<>();

    /** Required by JPA. */
    protected SaleJpa() {
    }
}
