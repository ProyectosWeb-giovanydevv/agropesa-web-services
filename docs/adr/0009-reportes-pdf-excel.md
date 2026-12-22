# 0009. Reports with the Strategy pattern on OpenPDF and Apache POI

- Status: Accepted
- Date: 2026-12-04

## Context

The same reports are needed on screen (JSON), in PDF and in Excel, with the company logo and details and a color design.

## Decision

- `ReportService` builds a neutral model, `ReportDocument` (letterhead, indicators, sections with typed columns), using `SectionBuilder`.
- Each format is a **strategy** (`ReportExporter`): `PdfReportExporter` with **OpenPDF** and `ExcelReportExporter` with **Apache POI**. `ReportExporters` selects the strategy from the `format` parameter.
- The color palette (passion fruit purple, yellow and green) lives in `ReportStyle`.
- In Excel, totals are `SUM` formulas so that the user can edit the file.

## Alternatives considered

- **JasperReports**: powerful, but heavy and based on separate XML templates.
- **HTML to PDF**: easier to design, but it adds a rendering engine.

## Consequences

- A new format (for example CSV) is one more class, with no changes to the reports.
- Both libraries have free licenses (LGPL/MPL and Apache 2.0).
