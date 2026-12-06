package pe.agropesa.sales.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.Kilograms;

/**
 * Factory lot (purchase line) settled by a factory sale. It keeps the kilograms bought at settlement time:
 * shrinkage is {@code kilograms bought − kilograms weighed by the factory}.
 *
 * @param purchaseLineId purchase line id (lot id)
 * @param purchaseId     purchase id
 * @param purchaseNumber purchase number
 * @param purchaseDate   date and time of the purchase
 * @param kilograms      kilograms bought
 */
public record SettledLot(UUID purchaseLineId, UUID purchaseId, long purchaseNumber, LocalDateTime purchaseDate,
                         Kilograms kilograms) {

    /** Validates the fields. */
    public SettledLot {
        Guard.notNull(purchaseLineId, "lote");
        Guard.notNull(purchaseId, "compra");
        Guard.notNull(purchaseDate, "fecha de compra");
        Guard.notNull(kilograms, "kilos");
    }
}
