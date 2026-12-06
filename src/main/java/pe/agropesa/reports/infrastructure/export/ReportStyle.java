package pe.agropesa.reports.infrastructure.export;

import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import pe.agropesa.reports.application.ReportDocument.DataType;
import pe.agropesa.reports.application.ReportDocument.Tone;

/**
 * Visual identity of the reports, taken from the passion fruit: purple of the peel, yellow of the pulp
 * and green of the leaf. The same palette is used by the PDF and the Excel exporters.
 */
final class ReportStyle {

    private ReportStyle() {
    }

    static final Color PURPLE = new Color(0x4B, 0x1D, 0x52);
    static final Color MEDIUM_PURPLE = new Color(0x7A, 0x3B, 0x82);
    static final Color LILAC = new Color(0xF1, 0xE6, 0xF3);
    static final Color YELLOW = new Color(0xF6, 0xC3, 0x24);
    static final Color CREAM = new Color(0xFF, 0xF8, 0xE1);
    static final Color GREEN = new Color(0x3F, 0x7D, 0x20);
    static final Color LIGHT_GREEN = new Color(0xE7, 0xF3, 0xDD);
    static final Color RED = new Color(0xB8, 0x32, 0x27);
    static final Color LIGHT_RED = new Color(0xFB, 0xE4, 0xE1);
    static final Color INK = new Color(0x2B, 0x22, 0x2E);
    static final Color GRAY = new Color(0x6E, 0x66, 0x72);
    static final Color LINE = new Color(0xE4, 0xDC, 0xE6);
    static final Color WHITE = Color.WHITE;
    static final Color DARK_YELLOW = new Color(0xB2, 0x84, 0x00);
    static final Color NEUTRAL_BACKGROUND = new Color(0xF7, 0xF4, 0xF8);

    /** Date format shown to the user (Peru). */
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Date and time format shown to the user (Peru). */
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final DecimalFormatSymbols SYMBOLS = DecimalFormatSymbols.getInstance(Locale.US);

    /**
     * Strong color of a tone, used for text and borders.
     *
     * @param tone the tone
     * @return the color
     */
    static Color strong(Tone tone) {
        return switch (tone) {
            case PRIMARY -> PURPLE;
            case POSITIVE -> GREEN;
            case NEGATIVE -> RED;
            case ACCENT -> DARK_YELLOW;
            case NEUTRAL -> MEDIUM_PURPLE;
        };
    }

    /**
     * Soft color of a tone, used for backgrounds.
     *
     * @param tone the tone
     * @return the color
     */
    static Color soft(Tone tone) {
        return switch (tone) {
            case PRIMARY -> LILAC;
            case POSITIVE -> LIGHT_GREEN;
            case NEGATIVE -> LIGHT_RED;
            case ACCENT -> CREAM;
            case NEUTRAL -> NEUTRAL_BACKGROUND;
        };
    }

    /**
     * Tells whether a data type is numeric (aligned to the right).
     *
     * @param type the data type
     * @return {@code true} for numbers
     */
    static boolean isNumeric(DataType type) {
        return type == DataType.INTEGER || type == DataType.KG || type == DataType.SOLES || type == DataType.PRICE
                || type == DataType.PERCENTAGE || type == DataType.DAYS;
    }

    /**
     * Formats a value as text for the PDF, using the Peruvian number format (1,234.56).
     *
     * @param value the value, may be {@code null}
     * @param type  how to format it
     * @return the formatted text, empty for {@code null}
     */
    static String text(Object value, DataType type) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return DATE_TIME.format(dateTime);
        }
        if (value instanceof LocalDate date) {
            return DATE.format(date);
        }
        if (value instanceof Number number && isNumeric(type)) {
            BigDecimal decimal = new BigDecimal(number.toString());
            return switch (type) {
                case INTEGER -> new DecimalFormat("#,##0", SYMBOLS).format(decimal);
                case KG -> new DecimalFormat("#,##0.00", SYMBOLS).format(decimal) + " kg";
                case SOLES -> "S/ " + new DecimalFormat("#,##0.00", SYMBOLS).format(decimal);
                case PRICE -> "S/ " + new DecimalFormat("#,##0.00##", SYMBOLS).format(decimal);
                case PERCENTAGE -> new DecimalFormat("#,##0.00", SYMBOLS).format(decimal) + " %";
                case DAYS -> new DecimalFormat("#,##0.#", SYMBOLS)
                        .format(decimal.setScale(1, RoundingMode.HALF_UP)) + " d";
                default -> decimal.toPlainString();
            };
        }
        return String.valueOf(value);
    }
}
