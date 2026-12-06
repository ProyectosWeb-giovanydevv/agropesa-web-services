package pe.agropesa.reports.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.agropesa.reports.application.DashboardService;
import pe.agropesa.reports.application.DashboardService.DashboardDto;
import pe.agropesa.reports.application.ReportDocument;
import pe.agropesa.reports.application.ReportFilter;
import pe.agropesa.reports.application.ReportService;
import pe.agropesa.reports.application.ReportType;
import pe.agropesa.reports.infrastructure.export.ReportExporter;
import pe.agropesa.reports.infrastructure.export.ReportExporters;
import pe.agropesa.shared.domain.ContainerType;

/** Dashboard, reports and the purchase receipt, as JSON or as a PDF / Excel download. */
@Tag(name = "Dashboard and reports")
@RestController
@RequestMapping("/api/v1")
class ReportController {

    private static final String JSON = "json";
    private static final String FILE_PREFIX = "agropesa-";

    private final ReportService reports;
    private final DashboardService dashboard;
    private final ReportExporters exporters;

    ReportController(ReportService reports, DashboardService dashboard, ReportExporters exporters) {
        this.reports = reports;
        this.dashboard = dashboard;
        this.exporters = exporters;
    }

    @Operation(summary = "Home screen: today's prices with their trend, today's and this month's totals, stock, "
            + "pending factory fruit, last purchase and sale, 30-day series and top suppliers")
    @GetMapping("/dashboard")
    DashboardDto dashboard() {
        return dashboard.get();
    }

    @Operation(summary = "Generate a report: format=json to show it on screen, pdf or xlsx to download it")
    @GetMapping("/reports/{type}")
    ResponseEntity<?> report(@PathVariable ReportType type,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                             @RequestParam(required = false) UUID supplierId,
                             @RequestParam(required = false) UUID buyerId,
                             @RequestParam(required = false) UUID gradeId,
                             @RequestParam(required = false) ContainerType containerType,
                             @Parameter(description = "json | pdf | xlsx") @RequestParam(defaultValue = JSON) String format) {
        ReportFilter filter = new ReportFilter(from, to, supplierId, buyerId, gradeId, containerType);
        return respond(reports.generate(type, filter), format);
    }

    @Operation(summary = "Receipt of one purchase with every weighing (to print and hand to the farmer)")
    @GetMapping("/purchases/{id}/receipt")
    ResponseEntity<?> receipt(@PathVariable UUID id,
                              @Parameter(description = "json | pdf | xlsx") @RequestParam(defaultValue = "pdf") String format) {
        return respond(reports.purchaseReceipt(id), format);
    }

    private ResponseEntity<?> respond(ReportDocument document, String format) {
        if (JSON.equalsIgnoreCase(format)) {
            return ResponseEntity.ok(document);
        }
        ReportExporter exporter = exporters.forFormat(format);
        String fileName = FILE_PREFIX + fileName(document) + "." + exporter.extension();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName, StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.parseMediaType(exporter.contentType()))
                .body(exporter.export(document));
    }

    /** "Liquidación al agricultor" from 2026-12-01 → {@code liquidacion-al-agricultor_2026-12-01}. */
    private static String fileName(ReportDocument document) {
        String base = Normalizer.normalize(document.title(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return base + "_" + document.from() + (document.from().equals(document.to()) ? "" : "_" + document.to());
    }
}
