package pe.agropesa.accounts.application;

import java.time.Instant;
import java.util.UUID;
import pe.agropesa.accounts.domain.Account;
import pe.agropesa.accounts.domain.AccountRole;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyStatus;

/** Input commands and output DTOs of the accounts context. */
public final class AccountDtos {

    private AccountDtos() {
    }

    /**
     * Signed-in user.
     *
     * @param id           account id
     * @param name         full name
     * @param email        login email
     * @param hasPassword  whether the account can sign in with a password
     * @param googleLinked whether a Google account is linked
     * @param role         role of the account
     * @param mustChangePassword whether the password is temporary and must be changed before working
     * @param termsVersion version of the terms the user accepted, or {@code null}
     */
    public record UserDto(UUID id, String name, String email, boolean hasPassword, boolean googleLinked,
                          AccountRole role, boolean mustChangePassword, String termsVersion) {

        static UserDto from(Account account) {
            return new UserDto(account.id(), account.name(), account.email().value(), account.hasPassword(),
                    account.googleSubject() != null, account.role(), account.mustChangePassword(),
                    account.termsVersion());
        }
    }

    /**
     * Company profile.
     *
     * @param id              company id
     * @param companyName     business name
     * @param ruc             RUC, or {@code null}
     * @param phone           phone, or {@code null}
     * @param address         address, or {@code null}
     * @param profileComplete {@code false} when the company was created with Google and still needs its data
     * @param hasLogo         whether a logo was uploaded
     * @param status          whether the company was approved and may work
     */
    public record CompanyDto(UUID id, String companyName, String ruc, String phone, String address,
                             boolean profileComplete, boolean hasLogo, CompanyStatus status) {

        static CompanyDto from(Company company, boolean hasLogo) {
            return new CompanyDto(company.id(), company.name(), company.ruc() == null ? null : company.ruc().number(),
                    company.phone(), company.address(), company.profileComplete(), hasLogo,
                    company.status());
        }
    }

    /**
     * Session returned by the sign-up and sign-in endpoints. After a sign-up there is no token until the company is
     * approved: {@code token} and {@code expiresAt} are {@code null} and {@code company.status} is {@code PENDING}.
     *
     * @param token     Bearer JWT, or {@code null} while the company waits for approval
     * @param tokenType always {@code Bearer}
     * @param expiresAt expiration of the token, or {@code null} without token
     * @param user      signed-in user
     * @param company   company of the user, or {@code null} for the platform administrator
     */
    public record SessionDto(String token, String tokenType, Instant expiresAt, UserDto user, CompanyDto company) {
    }

    /** Sign-up data: administrator and company. */
    public record RegisterCommand(String name, String email, String password, String companyName,
                                  String ruc, String phone, String address, boolean acceptTerms) {
    }

    /** New business data of the company. */
    public record CompanyProfileCommand(String companyName, String ruc, String phone, String address) {
    }

    /**
     * Report letterhead.
     *
     * @param name    business name
     * @param ruc     RUC, or {@code null}
     * @param phone   phone, or {@code null}
     * @param address address, or {@code null}
     * @param logo    logo bytes, or {@code null}
     */
    public record Letterhead(String name, String ruc, String phone, String address, byte[] logo) {
    }
}
