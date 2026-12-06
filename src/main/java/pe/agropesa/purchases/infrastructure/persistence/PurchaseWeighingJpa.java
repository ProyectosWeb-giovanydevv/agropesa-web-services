package pe.agropesa.purchases.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import pe.agropesa.shared.domain.ContainerType;

/** JPA entity of table {@code purchase_weighing}: one weighing of a purchase line. */
@Entity
@Table(name = "purchase_weighing")
public class PurchaseWeighingJpa {
    @Id
    UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "line_id")
    PurchaseLineJpa line;
    @Column(nullable = false)
    int number;
    @Column(nullable = false, precision = 12, scale = 2)
    BigDecimal kilograms;
    @Column(name = "container_count", nullable = false)
    int containerCount;
    @Enumerated(EnumType.STRING)
    @Column(name = "container_type", nullable = false, length = 10)
    ContainerType containerType;

    /** Required by JPA. */
    protected PurchaseWeighingJpa() {
    }
}
