package pe.agropesa.partners.domain;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: a supplier (farmer), a buyer or a factory. It is never deleted: it is deactivated so the
 * purchase and sale history is kept, and it stops appearing in the selectors.
 */
public class Partner {

    private final UUID id;
    private final UUID companyId;
    private final PartnerType type;
    private String name;
    private String document;
    private String phone;
    private String address;
    private String notes;
    private boolean active;
    private final LocalDateTime createdAt;
    private LocalDateTime deactivatedAt;

    private Partner(UUID id, UUID companyId, PartnerType type, String name, String document, String phone,
                    String address, String notes, boolean active, LocalDateTime createdAt, LocalDateTime deactivatedAt) {
        this.id = Guard.notNull(id, "id");
        this.companyId = Guard.notNull(companyId, "companyId");
        this.type = Guard.notNull(type, "tipo");
        this.createdAt = Guard.notNull(createdAt, "createdAt");
        this.active = active;
        this.deactivatedAt = deactivatedAt;
        apply(name, document, phone, address, notes);
    }

    /**
     * Factory for a new active partner.
     *
     * @return the partner
     */
    public static Partner register(UUID companyId, PartnerType type, String name, String document, String phone,
                                   String address, String notes, LocalDateTime now) {
        return new Partner(UUID.randomUUID(), companyId, type, name, document, phone, address, notes, true, now, null);
    }

    /**
     * Rebuilds a partner read from storage.
     *
     * @return the partner
     */
    public static Partner restore(UUID id, UUID companyId, PartnerType type, String name, String document,
                                  String phone, String address, String notes, boolean active,
                                  LocalDateTime createdAt, LocalDateTime deactivatedAt) {
        return new Partner(id, companyId, type, name, document, phone, address, notes, active, createdAt,
                deactivatedAt);
    }

    /** Replaces the contact data. */
    public void update(String name, String document, String phone, String address, String notes) {
        apply(name, document, phone, address, notes);
    }

    /**
     * Deactivates the partner; its history is kept.
     *
     * @param now current time
     */
    public void deactivate(LocalDateTime now) {
        if (!active) {
            throw new BusinessRuleException("ALREADY_DEACTIVATED", "Este registro ya estaba dado de baja");
        }
        active = false;
        deactivatedAt = now;
    }

    /** Activates the partner again. */
    public void reactivate() {
        active = true;
        deactivatedAt = null;
    }

    private void apply(String name, String document, String phone, String address, String notes) {
        this.name = Guard.text(name, "nombre", 120);
        this.document = validateDocument(document);
        this.phone = Guard.optionalText(phone, "teléfono", 30);
        this.address = Guard.optionalText(address, "dirección", 200);
        this.notes = Guard.optionalText(notes, "notas", 500);
    }

    /**
     * Optional identity document: DNI (8 digits), RUC (11 digits) or foreign resident card (9 to 12 alphanumerics).
     *
     * @param document typed document
     * @return the normalized document, or {@code null}
     */
    static String validateDocument(String document) {
        if (document == null || document.isBlank()) {
            return null;
        }
        String normalized = document.strip().toUpperCase(Locale.ROOT);
        Guard.check(normalized.matches("\\d{8}|\\d{11}|[A-Z0-9]{9,12}"), "INVALID_DOCUMENT",
                "El documento debe ser un DNI de 8 dígitos, un RUC de 11 o un carné de extranjería");
        return normalized;
    }

    /** @return partner id */
    public UUID id() {
        return id;
    }

    /** @return company (tenant) id */
    public UUID companyId() {
        return companyId;
    }

    /** @return commercial role */
    public PartnerType type() {
        return type;
    }

    /** @return full name or business name */
    public String name() {
        return name;
    }

    /** @return identity document, or {@code null} */
    public String document() {
        return document;
    }

    /** @return phone, or {@code null} */
    public String phone() {
        return phone;
    }

    /** @return address, or {@code null} */
    public String address() {
        return address;
    }

    /** @return free notes, or {@code null} */
    public String notes() {
        return notes;
    }

    /** @return {@code false} when deactivated */
    public boolean active() {
        return active;
    }

    /** @return creation time */
    public LocalDateTime createdAt() {
        return createdAt;
    }

    /** @return deactivation time, or {@code null} */
    public LocalDateTime deactivatedAt() {
        return deactivatedAt;
    }
}
