package pe.agropesa.accounts.domain;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import pe.agropesa.shared.domain.BusinessRuleException;
import pe.agropesa.shared.domain.Guard;

/**
 * Aggregate root: the administrator's business. Its id is the tenant: suppliers, purchases, sales and every
 * other record belong to one company. This data is printed in the header of the reports.
 */
public class Company {

    /** Maximum length of the business name. */
    public static final int NAME_MAX = 150;
    /** Maximum length of the reason of a status change. */
    public static final int REASON_MAX = 300;

    private final UUID id;
    private String name;
    private Ruc ruc;
    private String phone;
    private String address;
    private boolean profileComplete;
    private final LocalDateTime createdAt;
    private CompanyStatus status;
    private String statusReason;
    private LocalDateTime statusChangedAt;
    private LocalDateTime approvedAt;

    private Company(UUID id, String name, Ruc ruc, String phone, String address, boolean profileComplete,
                    LocalDateTime createdAt, CompanyStatus status, String statusReason,
                    LocalDateTime statusChangedAt, LocalDateTime approvedAt) {
        this.id = Guard.notNull(id, "id");
        this.createdAt = Guard.notNull(createdAt, "createdAt");
        this.profileComplete = profileComplete;
        this.status = Guard.notNull(status, "estado");
        this.statusReason = statusReason;
        this.statusChangedAt = statusChangedAt;
        this.approvedAt = approvedAt;
        apply(name, ruc, phone, address);
    }

    /**
     * Factory for the sign-up form: the profile is complete and the company waits for approval.
     *
     * @return a new company
     */
    public static Company register(String name, Ruc ruc, String phone, String address, LocalDateTime now) {
        return new Company(UUID.randomUUID(), name, ruc, phone, address, true, now,
                CompanyStatus.PENDING, null, now, null);
    }

    /**
     * Factory for the first Google sign-in: the business data must be completed later and the company waits for
     * approval.
     *
     * @param ownerName name of the owner shared by Google
     * @param now       current time
     * @return a provisional company named "Negocio de ..."
     */
    public static Company provisional(String ownerName, LocalDateTime now) {
        String name = ownerName == null || ownerName.isBlank() ? "Mi empresa" : "Negocio de " + ownerName.strip();
        return new Company(UUID.randomUUID(), name.length() > NAME_MAX ? name.substring(0, NAME_MAX) : name,
                null, null, null, false, now, CompanyStatus.PENDING, null, now, null);
    }

    /**
     * Rebuilds a company read from storage.
     *
     * @return the company
     */
    public static Company restore(UUID id, String name, Ruc ruc, String phone, String address, boolean profileComplete,
                                  LocalDateTime createdAt, CompanyStatus status, String statusReason,
                                  LocalDateTime statusChangedAt, LocalDateTime approvedAt) {
        return new Company(id, name, ruc, phone, address, profileComplete, createdAt, status, statusReason,
                statusChangedAt, approvedAt);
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

    /**
     * Accepts the sign-up. A rejected request can also be approved later.
     *
     * @param now current time
     */
    public void approve(LocalDateTime now) {
        changeStatus(Set.of(CompanyStatus.PENDING, CompanyStatus.REJECTED), CompanyStatus.ACTIVE, null, now);
        this.approvedAt = now;
    }

    /**
     * Turns down the sign-up.
     *
     * @param reason reason shown to the user when signing in
     * @param now    current time
     */
    public void reject(String reason, LocalDateTime now) {
        changeStatus(Set.of(CompanyStatus.PENDING), CompanyStatus.REJECTED,
                Guard.text(reason, "motivo", REASON_MAX), now);
    }

    /**
     * Blocks the company. Its data is kept.
     *
     * @param reason internal reason, only shown to the platform administrator
     * @param now    current time
     */
    public void suspend(String reason, LocalDateTime now) {
        changeStatus(Set.of(CompanyStatus.ACTIVE), CompanyStatus.SUSPENDED,
                Guard.text(reason, "motivo", REASON_MAX), now);
    }

    /** @param now current time; the company can work again */
    public void reactivate(LocalDateTime now) {
        changeStatus(Set.of(CompanyStatus.SUSPENDED), CompanyStatus.ACTIVE, null, now);
    }

    private void changeStatus(Set<CompanyStatus> allowed, CompanyStatus target, String reason, LocalDateTime now) {
        if (!allowed.contains(status)) {
            throw new BusinessRuleException("INVALID_STATUS_TRANSITION",
                    "La empresa ya cambió de estado y no admite esta acción. Actualiza la página");
        }
        this.status = target;
        this.statusReason = reason;
        this.statusChangedAt = now;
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

    /** @return current status */
    public CompanyStatus status() {
        return status;
    }

    /** @return reason of the rejection or suspension, or {@code null} */
    public String statusReason() {
        return statusReason;
    }

    /** @return time of the last status change, or {@code null} for companies older than this feature */
    public LocalDateTime statusChangedAt() {
        return statusChangedAt;
    }

    /** @return time of the approval, or {@code null} */
    public LocalDateTime approvedAt() {
        return approvedAt;
    }
}
