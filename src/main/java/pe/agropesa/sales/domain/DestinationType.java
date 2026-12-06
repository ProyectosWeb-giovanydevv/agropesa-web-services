package pe.agropesa.sales.domain;

/** Who the fruit is sold to: a buyer (first-grade fruit) or a factory (factory-grade fruit). */
public enum DestinationType {
    /** Sale of first-grade (or custom) fruit to a buyer. */
    BUYER,
    /** Sale of factory-grade fruit; it settles purchase lots and measures shrinkage. */
    FACTORY
}
