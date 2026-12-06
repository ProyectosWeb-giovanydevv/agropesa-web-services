# 0009. Reportes con Strategy sobre OpenPDF y Apache POI

- Estado: Aceptada
- Fecha: 2026-12-04

## Contexto

Se necesitan los mismos reportes en pantalla (JSON), PDF y Excel, con el logo y los datos de la empresa y un diseño a color.

## Decisión

- `ReportService` arma un modelo neutral, `ReportDocument` (membrete, indicadores, secciones con columnas tipadas), usando `SectionBuilder`.
- Cada formato es una **estrategia** (`ReportExporter`): `PdfReportExporter` con **OpenPDF** y `ExcelReportExporter` con **Apache POI**. `ReportExporters` elige la estrategia según `formato`.
- La paleta (morado, amarillo y verde maracuyá) vive en `Estilo`.
- En Excel los totales son fórmulas `SUM` para que el usuario pueda editar.

## Alternativas consideradas

- **JasperReports**: potente pero pesado y con plantillas XML aparte.
- **HTML a PDF**: más fácil de diseñar, pero suma un motor de renderizado.

## Consecuencias

- Un formato nuevo (por ejemplo CSV) es una clase más, sin tocar los reportes.
- Ambas librerías son de licencia libre (LGPL/MPL y Apache 2.0).
