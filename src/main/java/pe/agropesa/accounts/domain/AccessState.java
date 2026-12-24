package pe.agropesa.accounts.domain;

import pe.agropesa.shared.domain.ForbiddenException;

/**
 * Value object with the few fields that decide whether an account may use the system. Read on every request, so it is
 * loaded with a single query instead of the whole aggregates.
 *
 * @param role          role of the account
 * @param active        whether the account is enabled
 * @param mustChangePassword whether the password is temporary
 * @param companyStatus status of its company; ignored for the platform administrator, who has none
 * @param statusReason  reason of that status, or {@code null}
 */
public record AccessState(AccountRole role, boolean active, boolean mustChangePassword, CompanyStatus companyStatus,
                          String statusReason) {

    /**
     * @param account account that signs in
     * @param company its company, or {@code null} for the platform administrator
     * @return the state of both
     */
    public static AccessState of(Account account, Company company) {
        return new AccessState(account.role(), account.active(), account.mustChangePassword(),
                company == null ? null : company.status(), company == null ? null : company.statusReason());
    }

    /**
     * Ensures the account may work.
     *
     * @throws ForbiddenException with code {@code USER_INACTIVE}, {@code COMPANY_PENDING}, {@code COMPANY_SUSPENDED}
     *                            or {@code COMPANY_REJECTED}
     */
    public void ensureAllowed() {
        if (!active) {
            throw new ForbiddenException("USER_INACTIVE",
                    "Tu usuario está desactivado. Comunícate con el administrador");
        }
        if (role == AccountRole.PLATFORM_ADMIN) {
            return;
        }
        switch (companyStatus) {
            case ACTIVE -> {
            }
            case PENDING -> throw new ForbiddenException("COMPANY_PENDING",
                    "Tu cuenta está en revisión. Te avisaremos cuando sea aprobada");
            case SUSPENDED -> throw new ForbiddenException("COMPANY_SUSPENDED",
                    "Tu cuenta está suspendida. Comunícate con nosotros para reactivarla");
            case REJECTED -> throw new ForbiddenException("COMPANY_REJECTED",
                    "Tu solicitud de registro fue rechazada" + (statusReason == null ? "" : ". Motivo: " + statusReason));
        }
    }
}
