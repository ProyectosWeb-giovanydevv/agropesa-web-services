package pe.agropesa.catalog.domain;

import java.util.UUID;
import pe.agropesa.shared.domain.Guard;

/** Aggregate root: a traded fruit (passion fruit by default). Lets the business grow to other fruits. */
public class Product {

    /** Maximum length of the name. */
    public static final int NAME_MAX = 80;

    private final UUID id;
    private final UUID companyId;
    private String name;
    private boolean active;

    private Product(UUID id, UUID companyId, String name, boolean active) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        this.name = Guard.text(name, "nombre", NAME_MAX);
        this.active = active;
    }

    /** @return a new active product */
    public static Product create(UUID companyId, String name) {
        return new Product(UUID.randomUUID(), companyId, name, true);
    }

    /** @return a product read from storage */
    public static Product restore(UUID id, UUID companyId, String name, boolean active) {
        return new Product(id, companyId, name, active);
    }

    /** @param name new name */
    public void rename(String name) {
        this.name = Guard.text(name, "nombre", NAME_MAX);
    }

    /** @param active new state */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** @return product id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
    public UUID companyId() {
        return companyId;
    }

    /** @return name */
    public String name() {
        return name;
    }

    /** @return {@code false} when disabled */
    public boolean active() {
        return active;
    }
}
