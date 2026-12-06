package pe.agropesa.accounts.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.accounts.application.AccountDtos.CompanyDto;
import pe.agropesa.accounts.application.AccountDtos.CompanyProfileCommand;
import pe.agropesa.accounts.application.AccountDtos.Letterhead;
import pe.agropesa.accounts.domain.Company;
import pe.agropesa.accounts.domain.CompanyRepository;
import pe.agropesa.accounts.domain.Logo;
import pe.agropesa.accounts.domain.LogoRepository;
import pe.agropesa.accounts.domain.Ruc;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.NotFoundException;

/** Use cases of the company profile: business data and logo printed on the reports. */
@Service
public class CompanyService {

    private final CompanyRepository companies;
    private final LogoRepository logos;
    private final CurrentUser currentUser;

    /** Creates the service with its ports. */
    public CompanyService(CompanyRepository companies, LogoRepository logos, CurrentUser currentUser) {
        this.companies = companies;
        this.logos = logos;
        this.currentUser = currentUser;
    }

    /** @return the profile of the current company */
    @Transactional(readOnly = true)
    public CompanyDto get() {
        Company company = load(currentUser.companyId());
        return CompanyDto.from(company, hasLogo(company.id()));
    }

    /**
     * @param command new business data
     * @return the updated profile
     */
    @Transactional
    public CompanyDto update(CompanyProfileCommand command) {
        Company company = load(currentUser.companyId());
        Ruc ruc = Ruc.optional(command.ruc());
        if (ruc != null && companies.existsByRuc(ruc.number(), company.id())) {
            throw new ConflictException("RUC_ALREADY_REGISTERED", "Ya hay una empresa registrada con ese RUC");
        }
        company.updateProfile(command.companyName(), ruc, command.phone(), command.address());
        companies.save(company);
        return CompanyDto.from(company, hasLogo(company.id()));
    }

    /** @param content PNG or JPEG bytes, up to 1 MB */
    @Transactional
    public void changeLogo(byte[] content) {
        logos.save(currentUser.companyId(), Logo.of(content));
    }

    /** Removes the logo of the current company. */
    @Transactional
    public void removeLogo() {
        logos.delete(currentUser.companyId());
    }

    /** @return the logo of the current company, if any */
    @Transactional(readOnly = true)
    public Optional<Logo> logo() {
        return logos.findByCompany(currentUser.companyId());
    }

    /**
     * Header data for the reports (used by the reports context through its ACL).
     *
     * @param companyId company
     * @return the letterhead
     */
    @Transactional(readOnly = true)
    public Letterhead letterhead(UUID companyId) {
        Company company = load(companyId);
        return new Letterhead(company.name(), company.ruc() == null ? null : company.ruc().number(), company.phone(),
                company.address(), logos.findByCompany(companyId).map(Logo::content).orElse(null));
    }

    private boolean hasLogo(UUID companyId) {
        return logos.findByCompany(companyId).isPresent();
    }

    private Company load(UUID id) {
        return companies.findById(id).orElseThrow(() -> new NotFoundException("COMPANY", "la empresa", id));
    }
}
