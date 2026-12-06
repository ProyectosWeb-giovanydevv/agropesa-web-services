package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Ruc;

/** Persistence adapter of {@link Company}. */
@Repository
class CompanyRepositoryAdapter implements CompanyRepository {

    private final SpringDataCompanies companies;

    CompanyRepositoryAdapter(SpringDataCompanies companies) {
        this.companies = companies;
    }

    @Override
    public Optional<Company> findById(UUID id) {
        return companies.findById(id).map(row -> Company.restore(row.id, row.name,
                row.ruc == null ? null : new Ruc(row.ruc), row.phone, row.address, row.profileComplete, row.createdAt));
    }

    @Override
    public boolean existsByRuc(String ruc, UUID excludeCompanyId) {
        return excludeCompanyId == null
                ? companies.existsByRuc(ruc)
                : companies.existsByRucAndIdNot(ruc, excludeCompanyId);
    }

    @Override
    public Company save(Company company) {
        CompanyJpa row = companies.findById(company.id()).orElseGet(CompanyJpa::new);
        row.id = company.id();
        row.name = company.name();
        row.ruc = company.ruc() == null ? null : company.ruc().number();
        row.phone = company.phone();
        row.address = company.address();
        row.profileComplete = company.profileComplete();
        row.createdAt = company.createdAt();
        companies.save(row);
        return company;
    }
}
