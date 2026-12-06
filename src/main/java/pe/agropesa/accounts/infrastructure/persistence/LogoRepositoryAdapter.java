package pe.agropesa.accounts.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import pe.agropesa.accounts.domain.Logo;
import pe.agropesa.accounts.domain.LogoRepository;

/** Persistence adapter of {@link Logo}. */
@Repository
class LogoRepositoryAdapter implements LogoRepository {

    private final SpringDataLogos logos;

    LogoRepositoryAdapter(SpringDataLogos logos) {
        this.logos = logos;
    }

    @Override
    public Optional<Logo> findByCompany(UUID companyId) {
        return logos.findById(companyId).map(row -> new Logo(row.content, row.contentType));
    }

    @Override
    public void save(UUID companyId, Logo logo) {
        CompanyLogoJpa row = logos.findById(companyId).orElseGet(() -> new CompanyLogoJpa(companyId));
        row.content = logo.content();
        row.contentType = logo.contentType();
        logos.save(row);
    }

    @Override
    public void delete(UUID companyId) {
        logos.findById(companyId).ifPresent(logos::delete);
    }
}
