package pe.agropesa.reports.application;

/** Available reports. The title is printed in Spanish on screen, PDF and Excel. */
public enum ReportType {
    /** Settlement for one farmer, with every weighing. */
    FARMER_SETTLEMENT("Liquidación del agricultor"),
    /** Purchases in a date range. */
    PURCHASES("Reporte de compras"),
    /** Sales to buyers in a date range. */
    SALES("Reporte de ventas"),
    /** Factory sales and shrinkage. */
    FACTORY_SHRINKAGE("Fábrica y merma"),
    /** Ranking of farmers and buyers. */
    RANKING("Ranking de agricultores y compradores"),
    /** Business summary. */
    SUMMARY("Resumen del negocio"),
    /** Receipt of one purchase. */
    PURCHASE_RECEIPT("Comprobante de compra");

    private final String title;

    ReportType(String title) {
        this.title = title;
    }

    /** @return Spanish title */
    public String title() {
        return title;
    }
}
