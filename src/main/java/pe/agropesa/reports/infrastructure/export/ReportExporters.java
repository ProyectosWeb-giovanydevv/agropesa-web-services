package pe.agropesa.reports.infrastructure.export;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pe.agropesa.shared.domain.BusinessRuleException;

/**
 * Registry of export strategies by format (Factory). Adding CSV, for example, only needs another
 * {@code @Component} implementing {@link ReportExporter}.
 */
@Component
public class ReportExporters {

    private final Map<String, ReportExporter> byFormat;

    /**
     * Creates the registry.
     *
     * @param exporters every exporter bean
     */
    public ReportExporters(List<ReportExporter> exporters) {
        this.byFormat = exporters.stream().collect(Collectors.toMap(ReportExporter::format, Function.identity()));
    }

    /**
     * Finds the exporter for a format.
     *
     * @param format the format name, case insensitive
     * @return the exporter
     * @throws BusinessRuleException with code {@code INVALID_FORMAT} when the format is not supported
     */
    public ReportExporter forFormat(String format) {
        ReportExporter exporter = format == null ? null : byFormat.get(format.toLowerCase(Locale.ROOT));
        if (exporter == null) {
            throw new BusinessRuleException("INVALID_FORMAT",
                    "Formato no soportado. Usa: " + String.join(", ", byFormat.keySet()));
        }
        return exporter;
    }
}
