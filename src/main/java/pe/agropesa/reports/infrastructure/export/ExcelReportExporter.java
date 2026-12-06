package pe.agropesa.reports.infrastructure.export;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.ClientAnchor;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.PageMargin;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFDataFormat;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFPicture;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import pe.agropesa.reports.application.ReportDocument;
import pe.agropesa.reports.application.ReportDocument.Column;
import pe.agropesa.reports.application.ReportDocument.DataType;
import pe.agropesa.reports.application.ReportDocument.Indicator;
import pe.agropesa.reports.application.ReportDocument.Letterhead;
import pe.agropesa.reports.application.ReportDocument.Section;

/**
 * Draws a report as an Excel workbook (Apache POI) with the same colors as the PDF. Numbers are stored as numbers
 * (not text) with kg and soles formats, and totals are {@code SUM} formulas so the figures can be checked.
 * User-facing text is Spanish.
 */
@Component
class ExcelReportExporter implements ReportExporter {

    @Override
    public String format() {
        return "xlsx";
    }

    @Override
    public String contentType() {
        return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    }

    @Override
    public String extension() {
        return "xlsx";
    }

    @Override
    public byte[] export(ReportDocument report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            new SheetDrawing(workbook, report).draw();
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not generate the Excel file", e);
        }
    }

    /** State of one drawing (a single sheet). */
    private static final class SheetDrawing {

        private static final int MIN_COLUMNS = 6;
        private static final int MAX_PORTRAIT_COLUMNS = 7;

        private final XSSFWorkbook workbook;
        private final ReportDocument report;
        private final XSSFSheet sheet;
        private final int columnCount;
        private final XSSFDataFormat dataFormats;
        private final Map<String, XSSFCellStyle> styles = new HashMap<>();
        private final Map<String, XSSFFont> fonts = new HashMap<>();
        private final Map<Integer, XSSFColor> colors = new HashMap<>();
        private int currentRow = 0;

        SheetDrawing(XSSFWorkbook workbook, ReportDocument report) {
            this.workbook = workbook;
            this.report = report;
            this.sheet = workbook.createSheet(sheetName(report.title()));
            this.columnCount = Math.max(MIN_COLUMNS,
                    report.sections().stream().mapToInt(s -> s.columns().size()).max().orElse(MIN_COLUMNS));
            this.dataFormats = workbook.createDataFormat();
        }

        void draw() {
            sheet.setDisplayGridlines(false);
            sheet.getPrintSetup().setLandscape(columnCount > MAX_PORTRAIT_COLUMNS);
            sheet.getPrintSetup().setFitWidth((short) 1);
            sheet.getPrintSetup().setFitHeight((short) 0);
            sheet.setFitToPage(true);
            sheet.setMargin(PageMargin.LEFT, 0.4);
            sheet.setMargin(PageMargin.RIGHT, 0.4);
            for (int c = 0; c < columnCount; c++) {
                sheet.setColumnWidth(c, 15 * 256);
            }
            header();
            indicators();
            for (Section section : report.sections()) {
                section(section);
            }
            notes();
            fitColumnWidths();
        }

        /** Purple company band, yellow title row and green period stripe. */
        private void header() {
            int lastColumn = columnCount - 1;
            Letterhead company = report.company();
            XSSFCellStyle band = style("band", s -> {
                s.setFillForegroundColor(color(ReportStyle.PURPLE));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setVerticalAlignment(VerticalAlignment.CENTER);
            });
            for (int r = 0; r < 3; r++) {
                XSSFRow row = sheet.createRow(currentRow + r);
                row.setHeightInPoints(r == 0 ? 30 : 18);
                for (int c = 0; c <= lastColumn; c++) {
                    row.createCell(c).setCellStyle(band);
                }
            }
            writeText(currentRow, 0, company.name(), style("company", s -> {
                s.cloneStyleFrom(band);
                s.setFont(font(16, true, ReportStyle.WHITE));
            }));
            String contact = (company.ruc() == null ? "" : "RUC " + company.ruc())
                    + (company.phone() == null ? "" : (company.ruc() == null ? "" : "   ·   ") + "Tel. " + company.phone())
                    + (company.address() == null ? "" : "   ·   " + company.address());
            writeText(currentRow + 1, 0, contact, style("companyContact", s -> {
                s.cloneStyleFrom(band);
                s.setFont(font(10, false, ReportStyle.YELLOW));
            }));
            int textColumns = company.hasLogo() ? lastColumn - 2 : lastColumn;
            sheet.addMergedRegion(new CellRangeAddress(currentRow, currentRow, 0, textColumns));
            sheet.addMergedRegion(new CellRangeAddress(currentRow + 1, currentRow + 1, 0, textColumns));
            if (company.hasLogo()) {
                insertLogo(lastColumn);
            }

            XSSFCellStyle titleStyle = style("title", s -> {
                s.setFillForegroundColor(color(ReportStyle.YELLOW));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setFont(font(14, true, ReportStyle.PURPLE));
                s.setVerticalAlignment(VerticalAlignment.CENTER);
            });
            XSSFRow titleRow = sheet.createRow(currentRow + 3);
            titleRow.setHeightInPoints(26);
            for (int c = 0; c <= lastColumn; c++) {
                titleRow.createCell(c).setCellStyle(titleStyle);
            }
            writeText(currentRow + 3, 0,
                    report.title() + (report.subtitle() == null ? "" : "  —  " + report.subtitle()), titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(currentRow + 3, currentRow + 3, 0, textColumns));

            String period = report.from().equals(report.to())
                    ? "Día " + ReportStyle.DATE.format(report.from())
                    : "Del " + ReportStyle.DATE.format(report.from()) + " al " + ReportStyle.DATE.format(report.to());
            XSSFRow periodRow = sheet.createRow(currentRow + 4);
            XSSFCellStyle stripe = style("stripe", s -> {
                s.setFillForegroundColor(color(ReportStyle.GREEN));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setFont(font(9, false, ReportStyle.WHITE));
            });
            for (int c = 0; c <= lastColumn; c++) {
                periodRow.createCell(c).setCellStyle(stripe);
            }
            writeText(currentRow + 4, 0,
                    period + "   ·   Generado el " + ReportStyle.DATE_TIME.format(report.generatedAt()), stripe);
            sheet.addMergedRegion(new CellRangeAddress(currentRow + 4, currentRow + 4, 0, lastColumn));
            currentRow += 6;
        }

        /** Places the company logo over the last two columns of the header band, keeping its proportions. */
        private void insertLogo(int lastColumn) {
            byte[] logo = report.company().logo();
            boolean png = logo.length > 3 && (logo[0] & 0xFF) == 0x89;
            int pictureIndex = workbook.addPicture(logo, png ? Workbook.PICTURE_TYPE_PNG : Workbook.PICTURE_TYPE_JPEG);
            XSSFDrawing drawing = sheet.createDrawingPatriarch();
            XSSFClientAnchor anchor = new XSSFClientAnchor(0, 0, 0, 0, lastColumn - 1, currentRow, lastColumn + 1,
                    currentRow + 3);
            anchor.setAnchorType(ClientAnchor.AnchorType.MOVE_AND_RESIZE);
            XSSFPicture picture = drawing.createPicture(anchor, pictureIndex);
            double boxHeight = 66.0;
            double boxWidth = sheet.getColumnWidthInPixels(lastColumn - 1) + sheet.getColumnWidthInPixels(lastColumn);
            var size = picture.getImageDimension();
            double scale = Math.min(boxWidth / size.getWidth(), boxHeight / size.getHeight());
            picture.resize(Math.min(1.0, scale * size.getWidth() / boxWidth),
                    Math.min(1.0, scale * size.getHeight() / boxHeight));
        }

        /** Headline figures as cards two columns wide, several per row. */
        private void indicators() {
            if (report.indicators().isEmpty()) {
                return;
            }
            writeText(currentRow, 0, "Indicadores clave",
                    style("subtitle", s -> s.setFont(font(11, true, ReportStyle.PURPLE))));
            currentRow++;
            int perRow = Math.max(1, columnCount / 2);
            int column = 0;
            for (Indicator indicator : report.indicators()) {
                if (column + 1 >= columnCount) {
                    column = 0;
                    currentRow += 3;
                }
                card(indicator, currentRow, column);
                column += 2;
                if (column / 2 >= perRow) {
                    column = 0;
                    currentRow += 3;
                }
            }
            currentRow += column == 0 ? 1 : 4;
        }

        private void card(Indicator indicator, int rowIndex, int column) {
            XSSFCellStyle label = style("cardLabel" + indicator.tone(), s -> {
                s.setFillForegroundColor(color(ReportStyle.soft(indicator.tone())));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setFont(font(8, false, ReportStyle.GRAY));
                s.setBorderLeft(BorderStyle.THICK);
                s.setLeftBorderColor(color(ReportStyle.strong(indicator.tone())));
            });
            XSSFCellStyle value = style("cardValue" + indicator.tone() + indicator.type(), s -> {
                s.cloneStyleFrom(label);
                s.setFont(font(indicator.type() == DataType.TEXT ? 11 : 14, true, ReportStyle.strong(indicator.tone())));
                s.setDataFormat(dataFormat(indicator.type()));
                s.setAlignment(HorizontalAlignment.LEFT);
            });
            XSSFCellStyle detail = style("cardDetail" + indicator.tone(), s -> {
                s.cloneStyleFrom(label);
                s.setFont(font(8, false, ReportStyle.INK));
            });
            XSSFCellStyle fill = style("cardFill" + indicator.tone(), s -> {
                s.setFillForegroundColor(color(ReportStyle.soft(indicator.tone())));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            });
            for (int k = 0; k < 3; k++) {
                XSSFRow row = row(rowIndex + k);
                row.setHeightInPoints(k == 1 ? 22 : 14);
                row.createCell(column).setCellStyle(k == 0 ? label : k == 1 ? value : detail);
                row.createCell(column + 1).setCellStyle(fill);
                sheet.addMergedRegion(new CellRangeAddress(rowIndex + k, rowIndex + k, column, column + 1));
            }
            row(rowIndex).getCell(column).setCellValue(indicator.label());
            write(row(rowIndex + 1).getCell(column), indicator.value());
            if (indicator.detail() != null) {
                row(rowIndex + 2).getCell(column).setCellValue(indicator.detail());
            }
        }

        /** One table: green title, purple header, zebra rows, SUM totals and the explained summary. */
        private void section(Section section) {
            currentRow++;
            int width = section.columns().size();
            XSSFCellStyle titleStyle = style("sectionTitle", s -> {
                s.setFillForegroundColor(color(ReportStyle.GREEN));
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                s.setFont(font(11, true, ReportStyle.WHITE));
                s.setVerticalAlignment(VerticalAlignment.CENTER);
            });
            XSSFRow titleRow = row(currentRow);
            titleRow.setHeightInPoints(20);
            for (int c = 0; c < width; c++) {
                titleRow.createCell(c).setCellStyle(titleStyle);
            }
            titleRow.getCell(0).setCellValue("  " + section.title());
            if (width > 1) {
                sheet.addMergedRegion(new CellRangeAddress(currentRow, currentRow, 0, width - 1));
            }
            currentRow++;
            if (section.subtitle() != null) {
                writeText(currentRow, 0, section.subtitle(),
                        style("sectionSubtitle", s -> s.setFont(font(9, false, ReportStyle.GRAY))));
                currentRow++;
            }
            XSSFRow headerRow = row(currentRow);
            headerRow.setHeightInPoints(18);
            for (int c = 0; c < width; c++) {
                Column column = section.columns().get(c);
                boolean numeric = ReportStyle.isNumeric(column.type());
                XSSFCell cell = headerRow.createCell(c);
                cell.setCellValue(column.title());
                cell.setCellStyle(style("header" + numeric, s -> {
                    s.setFillForegroundColor(color(ReportStyle.PURPLE));
                    s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                    s.setFont(font(9, true, ReportStyle.WHITE));
                    s.setAlignment(numeric ? HorizontalAlignment.RIGHT : HorizontalAlignment.LEFT);
                    s.setVerticalAlignment(VerticalAlignment.CENTER);
                }));
            }
            currentRow++;
            int firstDataRow = currentRow;
            if (section.rows().isEmpty()) {
                writeText(currentRow, 0, "Sin registros en este periodo",
                        style("empty", s -> s.setFont(font(9, false, ReportStyle.GRAY))));
                currentRow++;
            }
            int index = 0;
            for (List<Object> values : section.rows()) {
                XSSFRow row = row(currentRow);
                boolean shaded = index++ % 2 == 1;
                for (int c = 0; c < width; c++) {
                    XSSFCell cell = row.createCell(c);
                    cell.setCellStyle(dataStyle(section.columns().get(c).type(), shaded, false));
                    write(cell, values.get(c));
                }
                currentRow++;
            }
            int lastDataRow = currentRow - 1;
            if (section.total() != null && !section.rows().isEmpty()) {
                XSSFRow row = row(currentRow);
                for (int c = 0; c < width; c++) {
                    DataType type = section.columns().get(c).type();
                    XSSFCell cell = row.createCell(c);
                    cell.setCellStyle(dataStyle(type, false, true));
                    Object value = section.total().get(c);
                    boolean summable = type == DataType.KG || type == DataType.SOLES || type == DataType.INTEGER;
                    if (value instanceof Number && summable) {
                        String letter = CellReference.convertNumToColString(c);
                        cell.setCellFormula("SUM(" + letter + (firstDataRow + 1) + ":" + letter + (lastDataRow + 1) + ")");
                    } else {
                        write(cell, value);
                    }
                }
                currentRow++;
            }
            if (!section.summary().isEmpty()) {
                XSSFRow row = row(currentRow);
                int column = Math.max(0, width - section.summary().size() * 2);
                for (Indicator item : section.summary()) {
                    XSSFCell label = row.createCell(column);
                    label.setCellValue(item.label() + ":");
                    label.setCellStyle(style("summaryLabel", s -> {
                        s.setFont(font(9, false, ReportStyle.GRAY));
                        s.setAlignment(HorizontalAlignment.RIGHT);
                    }));
                    XSSFCell value = row.createCell(column + 1);
                    write(value, item.value());
                    value.setCellStyle(style("summaryValue" + item.type(), s -> {
                        s.setFont(font(10, true, ReportStyle.GREEN));
                        s.setDataFormat(dataFormat(item.type()));
                    }));
                    column += 2;
                }
                currentRow++;
            }
        }

        private void notes() {
            if (report.notes().isEmpty()) {
                return;
            }
            currentRow++;
            for (String note : report.notes()) {
                writeText(currentRow++, 0, "• " + note, style("note", s -> s.setFont(font(8, false, ReportStyle.GRAY))));
            }
        }

        /** Widens each column to its longest value, between 13 and 45 characters. */
        private void fitColumnWidths() {
            Map<Integer, Integer> longest = new HashMap<>();
            for (Section section : report.sections()) {
                for (int c = 0; c < section.columns().size(); c++) {
                    DataType type = section.columns().get(c).type();
                    int length = section.columns().get(c).title().length();
                    for (List<Object> row : section.rows()) {
                        length = Math.max(length, ReportStyle.text(row.get(c), type).length());
                    }
                    longest.merge(c, length, Math::max);
                }
            }
            longest.forEach((c, length) -> sheet.setColumnWidth(c, Math.min(45, Math.max(13, length + 3)) * 256));
        }

        // -------- style helpers

        private XSSFCellStyle dataStyle(DataType type, boolean shaded, boolean total) {
            return style("data" + type + shaded + total, s -> {
                s.setDataFormat(dataFormat(type));
                s.setFont(font(9, total, total ? ReportStyle.PURPLE : ReportStyle.INK));
                s.setAlignment(ReportStyle.isNumeric(type) ? HorizontalAlignment.RIGHT : HorizontalAlignment.LEFT);
                Color background = total ? ReportStyle.LILAC : shaded ? ReportStyle.CREAM : null;
                if (background != null) {
                    s.setFillForegroundColor(color(background));
                    s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                }
                s.setBorderBottom(total ? BorderStyle.MEDIUM : BorderStyle.THIN);
                s.setBottomBorderColor(color(total ? ReportStyle.PURPLE : ReportStyle.LINE));
                if (total) {
                    s.setBorderTop(BorderStyle.MEDIUM);
                    s.setTopBorderColor(color(ReportStyle.PURPLE));
                }
            });
        }

        private short dataFormat(DataType type) {
            String pattern = switch (type) {
                case INTEGER -> "#,##0";
                case KG -> "#,##0.00 \"kg\"";
                case SOLES -> "\"S/\" #,##0.00;[Red]-\"S/\" #,##0.00";
                case PRICE -> "\"S/\" #,##0.00##";
                case PERCENTAGE -> "#,##0.00\" %\"";
                case DAYS -> "#,##0.0\" d\"";
                case DATE -> "dd/mm/yyyy";
                case DATE_TIME -> "dd/mm/yyyy hh:mm";
                case TEXT -> "@";
            };
            return dataFormats.getFormat(pattern);
        }

        private XSSFCellStyle style(String key, Consumer<XSSFCellStyle> configure) {
            return styles.computeIfAbsent(key, k -> {
                XSSFCellStyle created = workbook.createCellStyle();
                configure.accept(created);
                return created;
            });
        }

        private XSSFFont font(int size, boolean bold, Color color) {
            return fonts.computeIfAbsent(size + "-" + bold + "-" + color.getRGB(), k -> {
                XSSFFont created = workbook.createFont();
                created.setFontName("Calibri");
                created.setFontHeightInPoints((short) size);
                created.setBold(bold);
                created.setColor(color(color));
                return created;
            });
        }

        private XSSFColor color(Color color) {
            return colors.computeIfAbsent(color.getRGB(), k -> new XSSFColor(
                    new byte[]{(byte) color.getRed(), (byte) color.getGreen(), (byte) color.getBlue()}, null));
        }

        private XSSFRow row(int index) {
            XSSFRow row = sheet.getRow(index);
            return row != null ? row : sheet.createRow(index);
        }

        private void writeText(int rowIndex, int column, String value, XSSFCellStyle cellStyle) {
            XSSFRow row = row(rowIndex);
            XSSFCell cell = row.getCell(column) != null ? row.getCell(column) : row.createCell(column);
            cell.setCellValue(value);
            cell.setCellStyle(cellStyle);
        }

        private static void write(XSSFCell cell, Object value) {
            switch (value) {
                case null -> cell.setBlank();
                case BigDecimal decimal -> cell.setCellValue(decimal.doubleValue());
                case Number number -> cell.setCellValue(number.doubleValue());
                case LocalDateTime dateTime -> cell.setCellValue(dateTime);
                case LocalDate date -> cell.setCellValue(date);
                default -> cell.setCellValue(String.valueOf(value));
            }
        }

        /** Excel sheet names cannot contain {@code \ / ? * [ ] :} and are limited to 31 characters. */
        private static String sheetName(String title) {
            String clean = title.replaceAll("[\\\\/?*\\[\\]:]", " ");
            return clean.length() > 31 ? clean.substring(0, 31) : clean;
        }
    }
}
