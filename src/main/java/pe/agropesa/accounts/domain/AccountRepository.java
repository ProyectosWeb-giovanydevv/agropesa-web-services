package pe.agropesa.accounts.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port: persistence of {@link Account}. */
public interface AccountRepository {

    /** @return the account with that id, if any */
    Optional<Account> findById(UUID id);

    /** @return the account with that email, if any */
    Optional<Account> findByEmail(Email email);

    /** @return the account linked to that Google subject, if any */
    Optional<Account> findByGoogleSubject(String subject);

    /** @return the data that decides whether the account may work, if the account exists */
    Optional<AccessState> findAccessState(UUID id);

    /** @return the users of those companies, in the order they were created */
    List<Account> findByCompanies(Collection<UUID> companyIds);

    /** @return number of users of every company, without the platform administrators */
    long countCompanyUsers();

    /** @return every platform administrator */
    List<Account> findPlatformAdmins();

    /**
     * Inserts or updates the account.
     *
     * @param account account to store
     * @return the stored account
     */
    Account save(Account account);
}
