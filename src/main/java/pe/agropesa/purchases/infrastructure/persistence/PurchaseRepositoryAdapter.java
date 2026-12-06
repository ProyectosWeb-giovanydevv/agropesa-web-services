package pe.agropesa.purchases.infrastructure.persistence;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import pe.agropesa.purchases.domain.GradeRef;
import pe.agropesa.purchases.domain.Purchase;
import pe.agropesa.purchases.domain.PurchaseLine;
import pe.agropesa.purchases.domain.PurchaseRepository;
import pe.agropesa.purchases.domain.Weighing;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.PricePerKg;
import pe.agropesa.shared.domain.RecordStatus;

/** Repository + Data Mapper of the {@link Purchase} aggregate. Filters use the Specification pattern. */
@Repository
class PurchaseRepositoryAdapter implements PurchaseRepository {

    private final SpringDataPurchases jpa;

    PurchaseRepositoryAdapter(SpringDataPurchases jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Purchase> findById(UUID companyId, UUID id) {
        return jpa.findByIdAndCompanyId(id, companyId).map(PurchaseRepositoryAdapter::toDomain);
    }

    @Override
    public long nextNumber(UUID companyId) {
        return jpa.maxNumber(companyId) + 1;
    }

    @Override
    public List<Purchase> search(UUID companyId, Filter filter) {
        return jpa.findAll(specification(companyId, filter)).stream().map(PurchaseRepositoryAdapter::toDomain).toList();
    }

    @Override
    public List<Purchase> findByLines(UUID companyId, Collection<UUID> lineIds) {
        if (lineIds.isEmpty()) {
            return List.of();
        }
        return jpa.findByLines(companyId, lineIds).stream().map(PurchaseRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Map<UUID, BigDecimal> kilogramsByGrade(UUID companyId) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        for (Object[] row : jpa.kilogramsByGrade(companyId)) {
            result.put((UUID) row[0], (BigDecimal) row[1]);
        }
        return result;
    }

    /**
     * Builds the JPA specification of a filter.
     *
     * @return the specification
     */
    static Specification<PurchaseJpa> specification(UUID companyId, Filter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (filter.supplierId() != null) {
                predicates.add(cb.equal(root.get("supplierId"), filter.supplierId()));
            }
            if (filter.productId() != null) {
                predicates.add(cb.equal(root.get("productId"), filter.productId()));
            }
            if (filter.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("purchasedAt"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(cb.lessThan(root.get("purchasedAt"), filter.to()));
            }
            if (!filter.includeCancelled()) {
                predicates.add(cb.equal(root.get("status"), RecordStatus.REGISTERED));
            }
            if (filter.gradeId() != null) {
                Subquery<UUID> sub = query.subquery(UUID.class);
                Root<PurchaseLineJpa> line = sub.from(PurchaseLineJpa.class);
                sub.select(line.get("id")).where(cb.equal(line.get("purchase"), root),
                        cb.equal(line.get("gradeId"), filter.gradeId()));
                predicates.add(cb.exists(sub));
            }
            if (filter.containerType() != null) {
                Subquery<UUID> sub = query.subquery(UUID.class);
                Root<PurchaseWeighingJpa> weighing = sub.from(PurchaseWeighingJpa.class);
                Join<PurchaseWeighingJpa, PurchaseLineJpa> line = weighing.join("line");
                sub.select(weighing.get("id")).where(cb.equal(line.get("purchase"), root),
                        cb.equal(weighing.get("containerType"), filter.containerType()));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    @Override
    public Purchase save(Purchase purchase) {
        PurchaseJpa row = jpa.findById(purchase.id()).orElseGet(PurchaseJpa::new);
        row.id = purchase.id();
        row.companyId = purchase.companyId();
        row.number = purchase.number();
        row.supplierId = purchase.supplierId();
        row.productId = purchase.productId();
        row.purchasedAt = purchase.purchasedAt();
        row.totalKilograms = purchase.totalKilograms().value();
        row.totalAmount = purchase.totalAmount().amount();
        row.notes = purchase.notes();
        row.status = purchase.status();
        row.cancelledAt = purchase.cancelledAt();
        row.cancellationReason = purchase.cancellationReason();
        syncLines(row, purchase.lines());
        jpa.save(row);
        return purchase;
    }

    /** Updates the collection keeping the rows whose id is kept (identity of the lots). */
    private static void syncLines(PurchaseJpa row, List<PurchaseLine> lines) {
        Map<UUID, PurchaseLineJpa> existing = new HashMap<>();
        row.lines.forEach(line -> existing.put(line.id, line));
        List<PurchaseLineJpa> updated = new ArrayList<>();
        int position = 1;
        for (PurchaseLine line : lines) {
            PurchaseLineJpa lineRow = existing.getOrDefault(line.id(), new PurchaseLineJpa());
            lineRow.id = line.id();
            lineRow.purchase = row;
            lineRow.position = position++;
            lineRow.gradeId = line.grade().id();
            lineRow.gradeName = line.grade().name();
            lineRow.factoryDestination = line.grade().factoryDestination();
            lineRow.pricePerKg = line.price().value();
            lineRow.kilograms = line.kilograms().value();
            lineRow.subtotal = line.subtotal().amount();
            lineRow.weighings.clear();
            for (Weighing weighing : line.weighings()) {
                PurchaseWeighingJpa weighingRow = new PurchaseWeighingJpa();
                weighingRow.id = UUID.randomUUID();
                weighingRow.line = lineRow;
                weighingRow.number = weighing.number();
                weighingRow.kilograms = weighing.kilograms().value();
                weighingRow.containerCount = weighing.containerCount();
                weighingRow.containerType = weighing.containerType();
                lineRow.weighings.add(weighingRow);
            }
            updated.add(lineRow);
        }
        row.lines.clear();
        row.lines.addAll(updated);
    }

    private static Purchase toDomain(PurchaseJpa row) {
        List<PurchaseLine> lines = row.lines.stream().map(line -> new PurchaseLine(line.id,
                new GradeRef(line.gradeId, line.gradeName, line.factoryDestination), PricePerKg.of(line.pricePerKg),
                line.weighings.stream().map(w -> new Weighing(w.number, Kilograms.of(w.kilograms), w.containerCount,
                        w.containerType)).toList()))
                .toList();
        return Purchase.restore(row.id, row.companyId, row.number, row.supplierId, row.productId, row.purchasedAt,
                lines, row.notes, row.status, row.cancelledAt, row.cancellationReason);
    }
}
