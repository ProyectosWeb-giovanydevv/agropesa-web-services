package pe.agropesa.accounts.domain;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: the administrator's business. Its id is the tenant: suppliers, purchases, sales and every
 * other record belong to one company. This data is printed in the header of the reports.
 */
public class Company {

    /** Maximum length of the business name. */
    public static final int NAME_MAX = 150;

    private final UUID id;
    private String name;
    private Ruc ruc;
    private String phone;
    private String address;
    private boolean profileComplete;
    private final LocalDateTime createdAt;

    private Company(UUID id, String name, Ruc ruc, String phone, String address, boolean profileComplete,
                    LocalDateTime createdAt) {
        this.id = Guard.notNull(id, "id");
        this.createdAt = Guard.notNull(createdAt, "createdAt");
        this.profileComplete = profileComplete;
        apply(name, ruc, phone, address);
    }

    /**
     * Factory for the sign-up form: the profile is complete.
     *
     * @return a new company
     */
    public static Company register(String name, Ruc ruc, String phone, String address, LocalDateTime now) {
        return new Company(UUID.randomUUID(), name, ruc, phone, address, true, now);
    }

    /**
     * Factory for the first Google sign-in: the business data must be completed later.
     *
     * @param ownerName name of the owner shared by Google
     * @param now       current time
     * @return a provisional company named "Negocio de ..."
     */
    public static Company provisional(String ownerName, LocalDateTime now) {
        String name = ownerName == null || ownerName.isBlank() ? "Mi empresa" : "Negocio de " + ownerName.strip();
        return new Company(UUID.randomUUID(), name.length() > NAME_MAX ? name.substring(0, NAME_MAX) : name,
                null, null, null, false, now);
    }

    /**
     * Rebuilds a company read from storage.
     *
     * @return the company
     */
    public static Company restore(UUID id, String name, Ruc ruc, String phone, String address, boolean profileComplete,
                                  LocalDateTime createdAt) {
        return new Company(id, name, ruc, phone, address, profileComplete, createdAt);
    }

    /**
     * Updates the business data. After this the profile is complete.
     *
     * @param name    business name
     * @param ruc     optional RUC
     * @param phone   optional phone
     * @param address optional address
     */
    public void updateProfile(String name, Ruc ruc, String phone, String address) {
        apply(name, ruc, phone, address);
        this.profileComplete = true;
    }

    private void apply(String name, Ruc ruc, String phone, String address) {
        this.name = Guard.text(name, "nombre de la empresa", NAME_MAX);
        this.ruc = ruc;
        this.phone = Guard.optionalText(phone, "teléfono", 30);
        this.address = Guard.optionalText(address, "dirección", 200);
    }

    /** @return company id (tenant) */
    public UUID id() {
        return id;
    }

    /** @return business name */
    public String name() {
        return name;
    }

    /** @return RUC, or {@code null} */
    public Ruc ruc() {
        return ruc;
    }

    /** @return phone, or {@code null} */
    public String phone() {
        return phone;
    }

    /** @return address, or {@code null} */
    public String address() {
        return address;
    }

    /** @return {@code false} while a company created with Google still has provisional data */
    public boolean profileComplete() {
        return profileComplete;
    }

    /** @return creation time */
    public LocalDateTime createdAt() {
        return createdAt;
    }
}
