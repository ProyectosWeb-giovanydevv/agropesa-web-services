package pe.agropesa.catalog.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.Guard;
import pe.agropesa.shared.domain.PricePerKg;

/**
 * Immutable entry of the purchase price list. A new price never replaces the previous one: it is added with its
 * effective date, so the history is kept.
 *
 * @param id            price id
 * @param companyId     company (tenant) id
 * @param gradeId       grade the price applies to
 * @param price         price per kilogram
 * @param effectiveFrom first day the price applies
 * @param note          optional note
 * @param recordedAt    when it was recorded
 */
public record PurchasePrice(UUID id, UUID companyId, UUID gradeId, PricePerKg price, LocalDate effectiveFrom,
                            String note, LocalDateTime recordedAt) {

    /** Validates the fields. */
    public PurchasePrice {
        Guard.notNull(id, "id");
        Guard.notNull(companyId, "companyId");
        Guard.notNull(gradeId, "calidad");
        Guard.notNull(price, "precio");
        Guard.notNull(effectiveFrom, "vigente desde");
        note = Guard.optionalText(note, "nota", 200);
        Guard.notNull(recordedAt, "recordedAt");
    }

    /** @return a new price entry */
    public static PurchasePrice create(UUID companyId, UUID gradeId, PricePerKg price, LocalDate effectiveFrom,
                                       String note, LocalDateTime now) {
        return new PurchasePrice(UUID.randomUUID(), companyId, gradeId, price, effectiveFrom, note, now);
    }

    /**
     * Fixes a mistyped price (same id; the new value and date replace the old ones).
     *
     * @return the corrected entry
     */
    public PurchasePrice correct(PricePerKg newPrice, LocalDate newEffectiveFrom, String newNote) {
        return new PurchasePrice(id, companyId, gradeId, newPrice, newEffectiveFrom, newNote, recordedAt);
    }
}
