package pe.agropesa.accounts.domain;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Value object that sums up the users of a company.
 *
 * @param contactName  name of the first user, or {@code null} without users
 * @param contactEmail email of the first user, or {@code null} without users
 * @param count        number of users
 * @param lastLoginAt  last sign-in of any of them, or {@code null}
 */
public record CompanyUsers(String contactName, String contactEmail, long count, LocalDateTime lastLoginAt) {

    /**
     * @param accounts users of one company, in any order
     * @return their summary
     */
    public static CompanyUsers of(List<Account> accounts) {
        Account first = accounts.stream().min(Comparator.comparing(Account::createdAt)).orElse(null);
        LocalDateTime lastLogin = accounts.stream().map(Account::lastLoginAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
        return new CompanyUsers(first == null ? null : first.name(), first == null ? null : first.email().value(),
                accounts.size(), lastLogin);
    }
}
