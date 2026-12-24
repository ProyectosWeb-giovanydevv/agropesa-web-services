package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pe.agropesa.accounts.domain.AccountRole;
import pe.agropesa.accounts.domain.CompanyStatus;

/** Spring Data repository of {@link AccountJpa}. */
interface SpringDataAccounts extends JpaRepository<AccountJpa, UUID> {

    Optional<AccountJpa> findByEmail(String email);

    Optional<AccountJpa> findByGoogleSubject(String googleSubject);

    List<AccountJpa> findByRole(AccountRole role);

    List<AccountJpa> findByCompanyIdInOrderByCreatedAt(Collection<UUID> companyIds);

    long countByCompanyIdNot(UUID companyId);

    @Query("""
            select a.role as role, a.active as active, a.mustChangePassword as mustChangePassword,
                   c.status as status, c.statusReason as statusReason
            from AccountJpa a left join CompanyJpa c on c.id = a.companyId
            where a.id = :id""")
    Optional<AccessRow> findAccessRow(@Param("id") UUID id);

    /** Projection of the columns checked on every request. */
    interface AccessRow {
        AccountRole getRole();

        Boolean getActive();

        Boolean getMustChangePassword();

        CompanyStatus getStatus();

        String getStatusReason();
    }
}

/** Spring Data repository of {@link CompanyJpa}. */
interface SpringDataCompanies extends JpaRepository<CompanyJpa, UUID>, JpaSpecificationExecutor<CompanyJpa> {

    boolean existsByRucAndIdNot(String ruc, UUID id);

    boolean existsByRuc(String ruc);
}

/** Spring Data repository of {@link CompanyLogoJpa}. */
interface SpringDataLogos extends JpaRepository<CompanyLogoJpa, UUID> {
}
