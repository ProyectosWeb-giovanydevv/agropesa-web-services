package pe.agropesa.shared.domain;

/** Container in which the fruit is weighed or delivered. */
public enum ContainerType {
    /** Box ("caja"). */
    BOX("Caja"),
    /** Plastic crate ("jaba"). */
    CRATE("Jaba");

    private final String label;

    ContainerType(String label) {
        this.label = label;
    }

    /** @return Spanish label shown in reports */
    public String label() {
        return label;
    }
}
