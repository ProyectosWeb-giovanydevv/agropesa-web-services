package pe.agropesa.partners.domain;

/**
 * Commercial role of a contact: who we buy from, who buys the first-grade fruit and which factory buys
 * the factory-grade fruit.
 */
public enum PartnerType {
    /** Farmer that sells fruit to the business. */
    SUPPLIER("Proveedor", "el proveedor"),
    /** Customer that buys first-grade fruit. */
    BUYER("Comprador", "el comprador"),
    /** Factory that buys the factory-grade fruit. */
    FACTORY("Fábrica", "la fábrica");

    private final String label;
    private final String labelWithArticle;

    PartnerType(String label, String labelWithArticle) {
        this.label = label;
        this.labelWithArticle = labelWithArticle;
    }

    /** @return Spanish label shown to the user */
    public String label() {
        return label;
    }

    /** @return Spanish label with its article, for messages */
    public String labelWithArticle() {
        return labelWithArticle;
    }
}
