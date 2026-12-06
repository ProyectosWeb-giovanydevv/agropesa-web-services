package pe.agropesa.reports.infrastructure.export;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import org.openpdf.text.Chunk;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.ColumnText;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfPageEventHelper;
import org.openpdf.text.pdf.PdfWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import pe.agropesa.reports.application.ReportDocument;
import pe.agropesa.reports.application.ReportDocument.Column;
import pe.agropesa.reports.application.ReportDocument.DataType;
import pe.agropesa.reports.application.ReportDocument.Indicator;
import pe.agropesa.reports.application.ReportDocument.Section;

/** Draws a report as a PDF (OpenPDF) with the passion fruit visual identity. User-facing text is Spanish. */
@Component
class PdfReportExporter implements ReportExporter {

    private static final Logger log = LoggerFactory.getLogger(PdfReportExporter.class);
    private static final Color LIGHT_LILAC = new Color(0xE9, 0xD8, 0xEC);
    /** Sections with more columns than this are drawn on a landscape page. */
    private static final int MAX_PORTRAIT_COLUMNS = 7;
    /** Sections with up to this many rows are kept on one page. */
    private static final int KEEP_TOGETHER_ROWS = 25;

    @Override
    public String format() {
        return "pdf";
    }

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public String extension() {
        return "pdf";
    }

    private static Font font(float size, int style, Color color) {
        return new Font(Font.HELVETICA, size, style, color);
    }

    @Override
    public byte[] export(ReportDocument report) {
        boolean wide = report.sections().stream().anyMatch(s -> s.columns().size() > MAX_PORTRAIT_COLUMNS);
        Rectangle pageSize = wide ? PageSize.A4.rotate() : PageSize.A4;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(pageSize, 32, 32, 30, 46);
        PdfWriter writer = PdfWriter.getInstance(document, out);
        writer.setPageEvent(new Footer(report));
        document.addTitle(report.title());
        document.addCreator("AgroPesa");
        document.open();
        header(document, report);
        indicators(document, report.indicators());
        for (Section section : report.sections()) {
            section(document, section);
        }
        if (!report.notes().isEmpty()) {
            Paragraph notes = new Paragraph();
            notes.setSpacingBefore(10);
            for (String note : report.notes()) {
                notes.add(new Chunk("• " + note + "\n", font(8, Font.ITALIC, ReportStyle.GRAY)));
            }
            document.add(notes);
        }
        document.close();
        return out.toByteArray();
    }

    /** Purple company band on the left, yellow title band on the right and a green "leaf" stripe below. */
    private void header(Document document, ReportDocument report) {
        PdfPTable table = new PdfPTable(new float[]{58, 42});
        table.setWidthPercentage(100);
        table.setSpacingAfter(12);

        PdfPCell left = new PdfPCell();
        left.setBackgroundColor(ReportStyle.PURPLE);
        left.setBorder(Rectangle.NO_BORDER);
        left.setPadding(12);
        ReportDocument.Letterhead company = report.company();
        PdfPTable brand = new PdfPTable(company.hasLogo() ? new float[]{20, 80} : new float[]{100});
        brand.setWidthPercentage(100);
        if (company.hasLogo()) {
            try {
                Image logo = Image.getInstance(company.logo());
                logo.scaleToFit(56, 56);
                PdfPCell logoCell = new PdfPCell(logo, false);
                logoCell.setBorder(Rectangle.NO_BORDER);
                logoCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                logoCell.setBackgroundColor(ReportStyle.WHITE);
                logoCell.setPadding(4);
                brand.addCell(logoCell);
            } catch (Exception e) {
                log.warn("Could not draw the logo: {}", e.getMessage());
                brand = new PdfPTable(new float[]{100});
                brand.setWidthPercentage(100);
            }
        }
        PdfPCell details = new PdfPCell();
        details.setBorder(Rectangle.NO_BORDER);
        details.setPaddingLeft(8);
        details.addElement(new Paragraph(company.name(), font(16, Font.BOLD, ReportStyle.WHITE)));
        StringBuilder contact = new StringBuilder();
        if (company.ruc() != null) {
            contact.append("RUC ").append(company.ruc());
        }
        if (company.phone() != null) {
            contact.append(contact.isEmpty() ? "" : "   ·   ").append("Tel. ").append(company.phone());
        }
        if (!contact.isEmpty()) {
            details.addElement(new Paragraph(contact.toString(), font(9, Font.NORMAL, ReportStyle.YELLOW)));
        }
        if (company.address() != null) {
            details.addElement(new Paragraph(company.address(), font(8, Font.NORMAL, LIGHT_LILAC)));
        }
        brand.addCell(details);
        left.addElement(brand);
        table.addCell(left);

        PdfPCell right = new PdfPCell();
        right.setBackgroundColor(ReportStyle.YELLOW);
        right.setBorder(Rectangle.NO_BORDER);
        right.setPadding(12);
        Paragraph title = new Paragraph(report.title(), font(17, Font.BOLD, ReportStyle.PURPLE));
        title.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(title);
        if (report.subtitle() != null) {
            Paragraph subtitle = new Paragraph(report.subtitle(), font(9, Font.BOLD, ReportStyle.INK));
            subtitle.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(subtitle);
        }
        String period = report.from().equals(report.to())
                ? "Día " + ReportStyle.DATE.format(report.from())
                : "Del " + ReportStyle.DATE.format(report.from()) + " al " + ReportStyle.DATE.format(report.to());
        Paragraph periodText = new Paragraph(period, font(9, Font.NORMAL, ReportStyle.INK));
        periodText.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(periodText);
        table.addCell(right);

        PdfPCell stripe = new PdfPCell(new Phrase(" "));
        stripe.setColspan(2);
        stripe.setFixedHeight(4);
        stripe.setBorder(Rectangle.NO_BORDER);
        stripe.setBackgroundColor(ReportStyle.GREEN);
        table.addCell(stripe);
        document.add(table);
    }

    /** Headline figures as colored cards, up to four per row. */
    private void indicators(Document document, List<Indicator> indicators) {
        if (indicators.isEmpty()) {
            return;
        }
        int perRow = Math.min(4, indicators.size());
        PdfPTable table = new PdfPTable(perRow);
        table.setWidthPercentage(100);
        table.setSpacingAfter(10);
        for (Indicator indicator : indicators) {
            PdfPCell card = new PdfPCell();
            card.setBackgroundColor(ReportStyle.soft(indicator.tone()));
            card.setBorder(Rectangle.LEFT);
            card.setBorderWidthLeft(4);
            card.setBorderColorLeft(ReportStyle.strong(indicator.tone()));
            card.setPadding(7);
            card.setPaddingBottom(9);
            card.addElement(new Paragraph(indicator.label(), font(8, Font.NORMAL, ReportStyle.GRAY)));
            float valueSize = indicator.type() == DataType.TEXT ? 11 : 14;
            card.addElement(new Paragraph(ReportStyle.text(indicator.value(), indicator.type()),
                    font(valueSize, Font.BOLD, ReportStyle.strong(indicator.tone()))));
            if (indicator.detail() != null) {
                card.addElement(new Paragraph(indicator.detail(), font(7.5f, Font.NORMAL, ReportStyle.INK)));
            }
            table.addCell(card);
        }
        int remainder = indicators.size() % perRow;
        for (int k = 0; remainder != 0 && k < perRow - remainder; k++) {
            PdfPCell empty = new PdfPCell(new Phrase(""));
            empty.setBorder(Rectangle.NO_BORDER);
            table.addCell(empty);
        }
        document.add(table);
    }

    /** One table: title, header row, zebra rows, total row and the explained summary below it. */
    private void section(Document document, Section section) {
        int columnCount = section.columns().size();
        PdfPTable table = new PdfPTable(columnCount);
        table.setWidthPercentage(100);
        table.setHeaderRows(2);
        table.setSpacingBefore(8);
        table.setSpacingAfter(4);
        table.setKeepTogether(section.rows().size() <= KEEP_TOGETHER_ROWS);
        table.setWidths(widths(section.columns()));

        PdfPCell titleCell = new PdfPCell();
        titleCell.setColspan(columnCount);
        titleCell.setBorder(Rectangle.BOTTOM);
        titleCell.setBorderWidthBottom(2);
        titleCell.setBorderColorBottom(ReportStyle.YELLOW);
        titleCell.setPaddingBottom(5);
        Paragraph title = new Paragraph();
        title.add(new Chunk("■ ", font(11, Font.BOLD, ReportStyle.GREEN)));
        title.add(new Chunk(section.title(), font(11, Font.BOLD, ReportStyle.PURPLE)));
        if (section.subtitle() != null) {
            title.add(new Chunk("    " + section.subtitle(), font(8, Font.NORMAL, ReportStyle.GRAY)));
        }
        titleCell.addElement(title);
        table.addCell(titleCell);

        for (Column column : section.columns()) {
            PdfPCell header = new PdfPCell(new Phrase(column.title(), font(8, Font.BOLD, ReportStyle.WHITE)));
            header.setBackgroundColor(ReportStyle.PURPLE);
            header.setBorderColor(ReportStyle.PURPLE);
            header.setPadding(5);
            header.setHorizontalAlignment(ReportStyle.isNumeric(column.type()) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(header);
        }
        if (section.rows().isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin registros en este periodo", font(8, Font.ITALIC, ReportStyle.GRAY)));
            empty.setColspan(columnCount);
            empty.setPadding(8);
            empty.setBorderColor(ReportStyle.LINE);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(empty);
        }
        int index = 0;
        for (List<Object> row : section.rows()) {
            Color background = index++ % 2 == 0 ? ReportStyle.WHITE : ReportStyle.CREAM;
            for (int k = 0; k < row.size(); k++) {
                table.addCell(cell(row.get(k), section.columns().get(k).type(), background, false));
            }
        }
        if (section.total() != null && !section.rows().isEmpty()) {
            for (int k = 0; k < section.total().size(); k++) {
                table.addCell(cell(section.total().get(k), section.columns().get(k).type(), ReportStyle.LILAC, true));
            }
        }
        document.add(table);
        if (!section.summary().isEmpty()) {
            Paragraph summary = new Paragraph();
            summary.setAlignment(Element.ALIGN_RIGHT);
            summary.setSpacingAfter(6);
            int last = section.summary().size() - 1;
            for (int k = 0; k <= last; k++) {
                Indicator item = section.summary().get(k);
                summary.add(new Chunk((k == 0 ? "" : "     ") + item.label() + ": ", font(8.5f, Font.NORMAL, ReportStyle.GRAY)));
                summary.add(new Chunk(ReportStyle.text(item.value(), item.type()),
                        font(9.5f, Font.BOLD, k == last ? ReportStyle.GREEN : ReportStyle.PURPLE)));
            }
            document.add(summary);
        }
    }

    private static PdfPCell cell(Object value, DataType type, Color background, boolean total) {
        Color color = ReportStyle.INK;
        if (value instanceof BigDecimal decimal && decimal.signum() < 0) {
            color = ReportStyle.RED;
        }
        PdfPCell cell = new PdfPCell(new Phrase(ReportStyle.text(value, type),
                font(8, total ? Font.BOLD : Font.NORMAL, total ? ReportStyle.PURPLE : color)));
        cell.setBackgroundColor(background);
        cell.setBorder(Rectangle.BOTTOM);
        cell.setBorderColor(ReportStyle.LINE);
        cell.setPadding(4);
        cell.setPaddingBottom(5);
        cell.setHorizontalAlignment(ReportStyle.isNumeric(type) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
        if (total) {
            cell.setBorder(Rectangle.TOP);
            cell.setBorderWidthTop(1.2f);
            cell.setBorderColorTop(ReportStyle.PURPLE);
        }
        return cell;
    }

    private static float[] widths(List<Column> columns) {
        float[] widths = new float[columns.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = switch (columns.get(i).type()) {
                case TEXT -> 2.6f;
                case DATE_TIME -> 2.0f;
                case INTEGER, DAYS -> 0.9f;
                default -> 1.5f;
            };
        }
        return widths;
    }

    /** Footer on every page: company, generation time and page number. */
    private static final class Footer extends PdfPageEventHelper {

        private final ReportDocument report;

        Footer(ReportDocument report) {
            this.report = report;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte canvas = writer.getDirectContent();
            Rectangle page = document.getPageSize();
            canvas.saveState();
            canvas.setColorFill(ReportStyle.YELLOW);
            canvas.rectangle(0, 0, page.getWidth() * 0.62f, 6);
            canvas.fill();
            canvas.setColorFill(ReportStyle.GREEN);
            canvas.rectangle(page.getWidth() * 0.62f, 0, page.getWidth() * 0.38f, 6);
            canvas.fill();
            canvas.restoreState();
            Font footerFont = font(7.5f, Font.NORMAL, ReportStyle.GRAY);
            ReportDocument.Letterhead company = report.company();
            String left = company.name() + (company.ruc() == null ? "" : " · RUC " + company.ruc());
            ColumnText.showTextAligned(canvas, Element.ALIGN_LEFT, new Phrase(left, footerFont), document.left(), 18, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                    new Phrase("Generado el " + ReportStyle.DATE_TIME.format(report.generatedAt()), footerFont),
                    (document.left() + document.right()) / 2, 18, 0);
            ColumnText.showTextAligned(canvas, Element.ALIGN_RIGHT,
                    new Phrase("Página " + writer.getPageNumber(), font(7.5f, Font.BOLD, ReportStyle.PURPLE)),
                    document.right(), 18, 0);
        }
    }
}
