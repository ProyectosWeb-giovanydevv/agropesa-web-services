package pe.agropesa.accounts.application;

import java.time.LocalDateTime;
import java.util.UUID;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyStatus;
import pe.agropesa.accounts.domain.CompanyUsers;

/** Output DTOs of the platform administration. */
public final class AdminDtos {

    private AdminDtos() {
    }

    /**
     * Counters of the administration panel.
     *
     * @param pendingCompanies   sign-ups waiting for approval
     * @param activeCompanies    companies that can work
     * @param suspendedCompanies blocked companies
     * @param users              users of every company, without the platform administrator
     */
    public record SummaryDto(long pendingCompanies, long activeCompanies, long suspendedCompanies, long users) {
    }

    /**
     * Client company as seen by the platform administrator.
     *
     * @param id              company id
     * @param name            business name
     * @param ruc             RUC, or {@code null}
     * @param phone           phone, or {@code null}
     * @param address         address, or {@code null}
     * @param profileComplete {@code false} while a company created with Google has provisional data
     * @param contactName     name of its first user
     * @param contactEmail    email of its first user
     * @param usersCount      number of users
     * @param lastLoginAt     last sign-in of any of its users, or {@code null}
     * @param createdAt       sign-up time
     * @param status          current status
     * @param statusReason    reason of the rejection or suspension, or {@code null}
     * @param statusChangedAt last status change, or {@code null} for companies older than the approval
     * @param approvedAt      approval time, or {@code null}
     */
    public record AdminCompanyDto(UUID id, String name, String ruc, String phone, String address,
                                  boolean profileComplete, String contactName, String contactEmail, long usersCount,
                                  LocalDateTime lastLoginAt, LocalDateTime createdAt, CompanyStatus status,
                                  String statusReason, LocalDateTime statusChangedAt, LocalDateTime approvedAt) {

        static AdminCompanyDto from(Company company, CompanyUsers users) {
            return new AdminCompanyDto(company.id(), company.name(),
                    company.ruc() == null ? null : company.ruc().number(), company.phone(), company.address(),
                    company.profileComplete(), users.contactName(), users.contactEmail(), users.count(),
                    users.lastLoginAt(), company.createdAt(), company.status(), company.statusReason(),
                    company.statusChangedAt(), company.approvedAt());
        }
    }

    /**
     * User of a client company.
     *
     * @param id                 account id
     * @param companyId          company it belongs to
     * @param name               full name
     * @param email              login email
     * @param active             {@code false} when it was deactivated
     * @param mustChangePassword whether its password is temporary
     * @param googleLinked       whether it can sign in with Google
     * @param createdAt          creation time
     * @param lastLoginAt        last sign-in, or {@code null}
     */
    public record AdminUserDto(UUID id, UUID companyId, String name, String email, boolean active,
                               boolean mustChangePassword, boolean googleLinked, LocalDateTime createdAt,
                               LocalDateTime lastLoginAt) {

        static AdminUserDto from(Account account) {
            return new AdminUserDto(account.id(), account.companyId(), account.name(), account.email().value(),
                    account.active(), account.mustChangePassword(), account.googleSubject() != null,
                    account.createdAt(), account.lastLoginAt());
        }
    }

    /**
     * User with a new temporary password. The password is returned only this time: only its hash is stored.
     *
     * @param user              the user
     * @param temporaryPassword password to hand over; it must be changed after signing in
     */
    public record TemporaryPasswordDto(AdminUserDto user, String temporaryPassword) {

        /** Never prints the password. */
        @Override
        public String toString() {
            return "TemporaryPasswordDto[user=" + user.id() + "]";
        }
    }
}
