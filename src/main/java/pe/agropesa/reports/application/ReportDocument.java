package pe.agropesa.reports.application;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Single, format-independent model of a report. The screen receives it as JSON and the exporters (PDF, Excel)
 * draw it, so what is shown and what is downloaded always match.
 *
 * @param type        report type
 * @param title       Spanish title
 * @param subtitle    optional subtitle
 * @param from        first day covered
 * @param to          last day covered
 * @param generatedAt generation time
 * @param company     letterhead
 * @param indicators  headline figures
 * @param sections    tables
 * @param notes       footnotes
 */
public record ReportDocument(ReportType type, String title, String subtitle, LocalDate from, LocalDate to,
                             LocalDateTime generatedAt, Letterhead company, List<Indicator> indicators,
                             List<Section> sections, List<String> notes) {

    /** How a value is formatted. */
    public enum DataType { TEXT, INTEGER, KG, SOLES, PRICE, PERCENTAGE, DAYS, DATE, DATE_TIME }

    /** Color used to highlight an indicator. */
    public enum Tone { PRIMARY, POSITIVE, NEGATIVE, NEUTRAL, ACCENT }

    /**
     * Company data printed in the header.
     *
     * @param name    business name
     * @param ruc     RUC, or {@code null}
     * @param phone   phone, or {@code null}
     * @param address address, or {@code null}
     * @param logo    logo bytes (not serialized to JSON)
     */
    public record Letterhead(String name, String ruc, String phone, String address, @JsonIgnore byte[] logo) {

        /** @return {@code true} when there is a logo */
        public boolean hasLogo() {
            return logo != null && logo.length > 0;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Letterhead other && Objects.equals(name, other.name) && Objects.equals(ruc, other.ruc)
                    && Objects.equals(phone, other.phone) && Objects.equals(address, other.address)
                    && Arrays.equals(logo, other.logo);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, ruc, phone, address, Arrays.hashCode(logo));
        }

        @Override
        public String toString() {
            return "Letterhead[" + name + "]";
        }
    }

    /** A headline figure. */
    public record Indicator(String label, Object value, DataType type, String detail, Tone tone) {
    }

    /** A table column. */
    public record Column(String title, DataType type) {
    }

    /** A table with its title. {@code total} may be {@code null}; {@code summary} are small figures under the table. */
    public record Section(String title, String subtitle, List<Column> columns, List<List<Object>> rows,
                          List<Object> total, List<Indicator> summary) {
    }

    /** Builder of sections, so report generators read like the final document. */
    public static final class SectionBuilder {

        private final String title;
        private String subtitle;
        private final List<Column> columns = new ArrayList<>();
        private final List<List<Object>> rows = new ArrayList<>();
        private List<Object> total;
        private final List<Indicator> summary = new ArrayList<>();

        /** @param title section title */
        public SectionBuilder(String title) {
            this.title = title;
        }

        /** @return this builder */
        public SectionBuilder subtitle(String subtitle) {
            this.subtitle = subtitle;
            return this;
        }

        /** Adds a column. */
        public SectionBuilder column(String title, DataType type) {
            columns.add(new Column(title, type));
            return this;
        }

        /** Adds a row; it must have one value per column. */
        public SectionBuilder row(Object... values) {
            if (values.length != columns.size()) {
                throw new IllegalArgumentException("The row does not match the columns of " + title);
            }
            rows.add(Arrays.asList(values));
            return this;
        }

        /** Sets the total row; it must have one value per column. */
        public SectionBuilder total(Object... values) {
            if (values.length != columns.size()) {
                throw new IllegalArgumentException("The total does not match the columns of " + title);
            }
            this.total = Arrays.asList(values);
            return this;
        }

        /** Adds a small figure under the table. */
        public SectionBuilder summary(String label, Object value, DataType type) {
            summary.add(new Indicator(label, value, type, null, Tone.NEUTRAL));
            return this;
        }

        /** @return number of rows added */
        public int rowCount() {
            return rows.size();
        }

        /** @return the section */
        public Section build() {
            return new Section(title, subtitle, List.copyOf(columns), List.copyOf(rows), total, List.copyOf(summary));
        }
    }
}
