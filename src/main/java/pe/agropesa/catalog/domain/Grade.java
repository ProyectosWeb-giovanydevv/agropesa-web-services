package pe.agropesa.catalog.domain;

import java.util.UUID;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: quality grade of a product (first grade, factory grade or a custom one).
 * {@code factoryDestination} marks the fruit that is sold to factories (the "Fábrica" section).
 */
public class Grade {

    /** Maximum length of the name. */
    public static final int NAME_MAX = 60;

    private final UUID id;
    private final UUID companyId;
    private final UUID productId;
    private String name;
    private boolean factoryDestination;
    private boolean active;
    private int sortOrder;

    private Grade(UUID id, UUID companyId, UUID productId, String name, boolean factoryDestination, boolean active,
                  int sortOrder) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        this.productId = Guard.notNull(productId, "productId");
        this.name = Guard.text(name, "nombre", NAME_MAX);
        this.factoryDestination = factoryDestination;
        this.active = active;
        this.sortOrder = sortOrder;
    }

    /** @return a new active grade */
    public static Grade create(UUID companyId, UUID productId, String name, boolean factoryDestination, int sortOrder) {
        return new Grade(UUID.randomUUID(), companyId, productId, name, factoryDestination, true, sortOrder);
    }

    /** @return a grade read from storage */
    public static Grade restore(UUID id, UUID companyId, UUID productId, String name, boolean factoryDestination,
                                boolean active, int sortOrder) {
        return new Grade(id, companyId, productId, name, factoryDestination, active, sortOrder);
    }

    /** Updates name, destination and position. */
    public void update(String name, boolean factoryDestination, int sortOrder) {
        this.name = Guard.text(name, "nombre", NAME_MAX);
        this.factoryDestination = factoryDestination;
        this.sortOrder = sortOrder;
    }

    /** @param active new state */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** @return grade id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
    public UUID companyId() {
        return companyId;
    }

    /** @return product id */
    public UUID productId() {
        return productId;
    }

    /** @return name shown to the user, for example "Primera" */
    public String name() {
        return name;
    }

    /** @return {@code true} when this fruit is sold to factories */
    public boolean factoryDestination() {
        return factoryDestination;
    }

    /** @return {@code false} when disabled */
    public boolean active() {
        return active;
    }

    /** @return position in lists and forms */
    public int sortOrder() {
        return sortOrder;
    }
}
