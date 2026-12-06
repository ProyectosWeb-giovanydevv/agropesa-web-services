package pe.agropesa.purchases.infrastructure.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** JPA entity of table {@code purchase_line}: one grade block of a purchase. */
@Entity
@Table(name = "purchase_line")
public class PurchaseLineJpa {
    @Id
    UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_id")
    PurchaseJpa purchase;
    @Column(nullable = false)
    int position;
    @Column(name = "grade_id", nullable = false)
    UUID gradeId;
    @Column(name = "grade_name", nullable = false, length = 60)
    String gradeName;
    @Column(name = "factory_destination", nullable = false)
    boolean factoryDestination;
    @Column(name = "price_per_kg", nullable = false, precision = 12, scale = 4)
    BigDecimal pricePerKg;
    @Column(nullable = false, precision = 14, scale = 2)
    BigDecimal kilograms;
    @Column(nullable = false, precision = 14, scale = 2)
    BigDecimal subtotal;
    @OneToMany(mappedBy = "line", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number asc")
    List<PurchaseWeighingJpa> weighings = new ArrayList<>();

    /** Required by JPA. */
    protected PurchaseLineJpa() {
    }
}
