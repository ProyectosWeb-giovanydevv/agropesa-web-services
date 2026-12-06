package pe.agropesa.reports.application;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import pe.agropesa.shared.application.DateRange;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.ContainerType;

/**
 * Report filters. The date range is required (up to 400 days) so a report never becomes unmanageable.
 *
 * @param from          first day
 * @param to            last day
 * @param supplierId    optional supplier
 * @param buyerId       optional buyer or factory
 * @param gradeId       optional grade
 * @param containerType optional container type
 */
public record ReportFilter(LocalDate from, LocalDate to, UUID supplierId, UUID buyerId, UUID gradeId,
                           ContainerType containerType) {

    /** Maximum days a report may cover. */
    public static final int MAX_DAYS = 400;

    /** Validates the range. */
    public ReportFilter {
        if (from == null || to == null) {
            throw new BusinessRuleException("RANGE_REQUIRED", "Indica las fechas 'desde' y 'hasta' del reporte");
        }
        if (from.isAfter(to)) {
            throw new BusinessRuleException("INVALID_DATE_RANGE", "La fecha 'desde' no puede ser posterior a 'hasta'");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new BusinessRuleException("RANGE_TOO_LONG",
                    "El reporte puede abarcar como máximo " + MAX_DAYS + " días");
        }
    }

    /** @return the range as a {@link DateRange} */
    public DateRange range() {
        return new DateRange(from, to);
    }
}
