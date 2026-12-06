package pe.agropesa.shared.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import pe.agropesa.shared.domain.BusinessRuleException;

/**
 * Inclusive date range. Either end may be missing.
 *
 * @param from first day included, or {@code null}
 * @param to   last day included, or {@code null}
 */
public record DateRange(LocalDate from, LocalDate to) {

    /** Validates that {@code from} is not after {@code to}. */
    public DateRange {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessRuleException("INVALID_DATE_RANGE", "La fecha 'desde' no puede ser posterior a 'hasta'");
        }
    }

    /** @return start of {@code from}, or {@code null} */
    public LocalDateTime start() {
        return from == null ? null : from.atStartOfDay();
    }

    /** @return exclusive upper bound: start of the day after {@code to}, or {@code null} */
    public LocalDateTime endExclusive() {
        return to == null ? null : to.plusDays(1).atStartOfDay();
    }
}
