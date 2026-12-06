package pe.agropesa.purchases.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import pe.agropesa.shared.domain.ContainerType;

/** Port: persistence of {@link Purchase}. Every method is scoped to one company. */
public interface PurchaseRepository {

    /** @return the purchase, if it belongs to the company */
    Optional<Purchase> findById(UUID companyId, UUID id);

    /** Inserts or updates the purchase with its lines and weighings. */
    Purchase save(Purchase purchase);

    /** @return the next correlative number of the company */
    long nextNumber(UUID companyId);

    /** @return purchases matching the optional filters ({@code null} means no filter) */
    List<Purchase> search(UUID companyId, Filter filter);

    /** @return purchases that contain any of those lines */
    List<Purchase> findByLines(UUID companyId, Collection<UUID> lineIds);

    /** @return kilograms bought (active purchases) grouped by grade id */
    Map<UUID, BigDecimal> kilogramsByGrade(UUID companyId);

    /**
     * Search filter. The date range is {@code [from, to)}.
     *
     * @param supplierId    supplier, or {@code null}
     * @param productId     product, or {@code null}
     * @param gradeId       purchases that contain this grade, or {@code null}
     * @param containerType purchases with a weighing in this container, or {@code null}
     * @param from          first instant included, or {@code null}
     * @param to            first instant excluded, or {@code null}
     * @param includeCancelled whether cancelled purchases are returned too
     */
    record Filter(UUID supplierId, UUID productId, UUID gradeId, ContainerType containerType, LocalDateTime from,
                  LocalDateTime to, boolean includeCancelled) {
    }
}
