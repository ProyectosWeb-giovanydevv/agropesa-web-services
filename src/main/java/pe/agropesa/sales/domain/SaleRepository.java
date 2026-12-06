package pe.agropesa.sales.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Port: persistence of {@link Sale}. Every method is scoped to one company. */
public interface SaleRepository {

    /** @return the sale, if it belongs to the company */
    Optional<Sale> findById(UUID companyId, UUID id);

    /** Inserts or updates the sale. */
    Sale save(Sale sale);

    /** @return the next correlative number of the company */
    long nextNumber(UUID companyId);

    /** @return sales matching the optional filters */
    List<Sale> search(UUID companyId, Filter filter);

    /**
     * Purchase lines settled by active sales.
     *
     * @param among         restrict to these lines, or {@code null} for all
     * @param excludeSaleId ignore this sale (used while correcting it), or {@code null}
     * @return settled line ids
     */
    Set<UUID> settledLots(UUID companyId, Collection<UUID> among, UUID excludeSaleId);

    /** @return kilograms sold by grade in active sales without lots (first grade and custom grades) */
    Map<UUID, BigDecimal> kilogramsSoldWithoutLotsByGrade(UUID companyId);

    /**
     * @return kilograms settled (sold + shrinkage, without the carry-over) by grade in active factory sales
     */
    Map<UUID, BigDecimal> settledLotKilogramsByGrade(UUID companyId);

    /**
     * Active factory sales that left fruit for the next delivery.
     *
     * @return those sales
     */
    List<Sale> withCarryover(UUID companyId);

    /**
     * Search filter. The date range is {@code [from, to)}.
     *
     * @param customerId    buyer or factory, or {@code null}
     * @param destination   destination, or {@code null}
     * @param productId     product, or {@code null}
     * @param gradeId       grade, or {@code null}
     * @param from          first instant included, or {@code null}
     * @param to            first instant excluded, or {@code null}
     * @param includeCancelled whether cancelled sales are returned too
     */
    record Filter(UUID customerId, DestinationType destination, UUID productId, UUID gradeId, LocalDateTime from,
                  LocalDateTime to, boolean includeCancelled) {
    }
}
