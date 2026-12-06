package pe.agropesa.sales.infrastructure.persistence;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import pe.agropesa.sales.domain.Sale;
import pe.agropesa.sales.domain.SaleRepository;
import pe.agropesa.sales.domain.SaleWeighing;
import pe.agropesa.sales.domain.SettledLot;
import pe.agropesa.sales.domain.SoldGrade;
import pe.agropesa.shared.domain.Kilograms;
import pe.agropesa.shared.domain.PricePerKg;
import pe.agropesa.shared.domain.RecordStatus;

/** Repository + Data Mapper of the {@link Sale} aggregate. */
@Repository
class SaleRepositoryAdapter implements SaleRepository {

    private final SpringDataSales jpa;

    SaleRepositoryAdapter(SpringDataSales jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Sale> findById(UUID companyId, UUID id) {
        return jpa.findByIdAndCompanyId(id, companyId).map(SaleRepositoryAdapter::toDomain);
    }

    @Override
    public long nextNumber(UUID companyId) {
        return jpa.maxNumber(companyId) + 1;
    }

    @Override
    public List<Sale> search(UUID companyId, Filter filter) {
        Specification<SaleJpa> specification = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (filter.customerId() != null) {
                predicates.add(cb.equal(root.get("customerId"), filter.customerId()));
            }
            if (filter.destination() != null) {
                predicates.add(cb.equal(root.get("destination"), filter.destination()));
            }
            if (filter.productId() != null) {
                predicates.add(cb.equal(root.get("productId"), filter.productId()));
            }
            if (filter.gradeId() != null) {
                predicates.add(cb.equal(root.get("gradeId"), filter.gradeId()));
            }
            if (filter.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("soldAt"), filter.from()));
            }
            if (filter.to() != null) {
                predicates.add(cb.lessThan(root.get("soldAt"), filter.to()));
            }
            if (!filter.includeCancelled()) {
                predicates.add(cb.equal(root.get("status"), RecordStatus.REGISTERED));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return jpa.findAll(specification).stream().map(SaleRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Set<UUID> settledLots(UUID companyId, Collection<UUID> among, UUID excludeSaleId) {
        if (among != null) {
            if (among.isEmpty()) {
                return Set.of();
            }
            Set<UUID> result = new HashSet<>(jpa.settledLotsAmong(companyId, among));
            if (excludeSaleId != null) {
                jpa.findById(excludeSaleId).ifPresent(sale -> sale.lots.forEach(lot -> result.remove(lot.purchaseLineId)));
            }
            return result;
        }
        return new HashSet<>(excludeSaleId == null ? jpa.settledLots(companyId)
                : jpa.settledLotsExcept(companyId, excludeSaleId));
    }

    @Override
    public Map<UUID, BigDecimal> kilogramsSoldWithoutLotsByGrade(UUID companyId) {
        return toMap(jpa.kilogramsWithoutLots(companyId));
    }

    @Override
    public Map<UUID, BigDecimal> settledLotKilogramsByGrade(UUID companyId) {
        return toMap(jpa.lotKilograms(companyId));
    }

    @Override
    public List<Sale> withCarryover(UUID companyId) {
        return jpa.withCarryover(companyId).stream().map(SaleRepositoryAdapter::toDomain).toList();
    }

    private static Map<UUID, BigDecimal> toMap(List<Object[]> rows) {
        Map<UUID, BigDecimal> result = new HashMap<>();
        rows.forEach(row -> result.put((UUID) row[0], (BigDecimal) row[1]));
        return result;
    }

    @Override
    public Sale save(Sale sale) {
        SaleJpa row = jpa.findById(sale.id()).orElseGet(SaleJpa::new);
        row.id = sale.id();
        row.companyId = sale.companyId();
        row.number = sale.number();
        row.customerId = sale.customerId();
        row.destination = sale.destination();
        row.productId = sale.productId();
        row.gradeId = sale.grade().id();
        row.gradeName = sale.grade().name();
        row.factoryDestination = sale.grade().factoryDestination();
        row.soldAt = sale.soldAt();
        row.pricePerKg = sale.price().value();
        row.kilograms = sale.kilograms().value();
        row.totalAmount = sale.totalAmount().amount();
        row.lotKilograms = sale.lotKilograms().value();
        row.shrinkageKilograms = sale.shrinkageKilograms();
        row.carriedOverKilograms = sale.carriedOverKilograms().value();
        row.carriedOverCost = sale.carriedOverCost();
        row.notes = sale.notes();
        row.status = sale.status();
        row.cancelledAt = sale.cancelledAt();
        row.cancellationReason = sale.cancellationReason();
        row.weighings.clear();
        for (SaleWeighing weighing : sale.weighings()) {
            SaleWeighingJpa weighingRow = new SaleWeighingJpa();
            weighingRow.id = UUID.randomUUID();
            weighingRow.sale = row;
            weighingRow.number = weighing.number();
            weighingRow.kilograms = weighing.kilograms().value();
            weighingRow.containerCount = weighing.containerCount();
            weighingRow.containerType = weighing.containerType();
            row.weighings.add(weighingRow);
        }
        row.lots.clear();
        for (SettledLot lot : sale.lots()) {
            SaleLotJpa lotRow = new SaleLotJpa();
            lotRow.id = UUID.randomUUID();
            lotRow.sale = row;
            lotRow.purchaseLineId = lot.purchaseLineId();
            lotRow.purchaseId = lot.purchaseId();
            lotRow.purchaseNumber = lot.purchaseNumber();
            lotRow.purchaseDate = lot.purchaseDate();
            lotRow.kilograms = lot.kilograms().value();
            lotRow.carryOver = lot.carryOver();
            row.lots.add(lotRow);
        }
        jpa.save(row);
        return sale;
    }

    private static Sale toDomain(SaleJpa row) {
        return Sale.restore(row.id, row.companyId, row.number, row.customerId, row.destination, row.productId,
                new SoldGrade(row.gradeId, row.gradeName, row.factoryDestination), row.soldAt, PricePerKg.of(row.pricePerKg),
                Kilograms.of(row.kilograms),
                row.weighings.stream().map(w -> new SaleWeighing(w.number, Kilograms.of(w.kilograms),
                        w.containerCount, w.containerType)).toList(),
                row.lots.stream().map(lot -> new SettledLot(lot.purchaseLineId, lot.purchaseId, lot.purchaseNumber,
                        lot.purchaseDate, Kilograms.of(lot.kilograms), Boolean.TRUE.equals(lot.carryOver))).toList(),
                new Sale.Carryover(row.carriedOverKilograms == null ? Kilograms.ZERO
                        : Kilograms.of(row.carriedOverKilograms), row.carriedOverCost),
                row.notes, row.status, row.cancelledAt, row.cancellationReason);
    }
}
