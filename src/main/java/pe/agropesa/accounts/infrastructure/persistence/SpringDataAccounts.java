package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data repository of {@link AccountJpa}. */
interface SpringDataAccounts extends JpaRepository<AccountJpa, UUID> {

    Optional<AccountJpa> findByEmail(String email);

    Optional<AccountJpa> findByGoogleSubject(String googleSubject);
}

/** Spring Data repository of {@link CompanyJpa}. */
interface SpringDataCompanies extends JpaRepository<CompanyJpa, UUID> {

    boolean existsByRucAndIdNot(String ruc, UUID id);

    boolean existsByRuc(String ruc);
}

/** Spring Data repository of {@link CompanyLogoJpa}. */
interface SpringDataLogos extends JpaRepository<CompanyLogoJpa, UUID> {
}
