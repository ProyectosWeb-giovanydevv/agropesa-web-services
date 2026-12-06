package pe.agropesa.reports.infrastructure.export;

import pe.agropesa.reports.application.ReportDocument;

/** Export strategy (Strategy pattern): each format knows how to draw the same {@link ReportDocument}. */
public interface ReportExporter {

    /**
     * Format name used in the {@code format} query parameter.
     *
     * @return for example {@code pdf} or {@code xlsx}
     */
    String format();

    /**
     * HTTP content type of the generated file.
     *
     * @return the media type
     */
    String contentType();

    /**
     * File extension, without the dot.
     *
     * @return the extension
     */
    String extension();

    /**
     * Draws the document.
     *
     * @param document the report
     * @return the file bytes
     */
    byte[] export(ReportDocument document);
}
