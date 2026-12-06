package pe.agropesa.partners.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import pe.agropesa.partners.domain.Partner;
import pe.agropesa.partners.domain.PartnerRepository;
import pe.agropesa.partners.domain.PartnerType;

/** Persistence adapter (Repository + Data Mapper) of {@link Partner}. */
@Repository
class PartnerRepositoryAdapter implements PartnerRepository {

    private final SpringDataPartners jpa;

    PartnerRepositoryAdapter(SpringDataPartners jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Partner> findById(UUID companyId, PartnerType type, UUID id) {
        return jpa.findByIdAndCompanyIdAndType(id, companyId, type).map(PartnerRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<Partner> findByIdAnyType(UUID companyId, UUID id) {
        return jpa.findByIdAndCompanyId(id, companyId).map(PartnerRepositoryAdapter::toDomain);
    }

    @Override
    public List<Partner> search(UUID companyId, PartnerType type, Boolean active, String text) {
        String pattern = text == null || text.isBlank() ? null
                : "%" + text.strip().toLowerCase(Locale.ROOT).replace("%", "").replace("_", "") + "%";
        return jpa.search(companyId, type, active, pattern).stream().map(PartnerRepositoryAdapter::toDomain).toList();
    }

    @Override
    public boolean existsDocument(UUID companyId, PartnerType type, String document, UUID excludeId) {
        return jpa.existsDocument(companyId, type, document, excludeId);
    }

    @Override
    public List<Partner> findByIds(UUID companyId, Collection<UUID> ids) {
        return jpa.findByCompanyIdAndIdIn(companyId, ids).stream().map(PartnerRepositoryAdapter::toDomain).toList();
    }

    @Override
    public Partner save(Partner partner) {
        PartnerJpa row = jpa.findById(partner.id()).orElseGet(PartnerJpa::new);
        row.id = partner.id();
        row.companyId = partner.companyId();
        row.type = partner.type();
        row.name = partner.name();
        row.document = partner.document();
        row.phone = partner.phone();
        row.address = partner.address();
        row.notes = partner.notes();
        row.active = partner.active();
        row.createdAt = partner.createdAt();
        row.deactivatedAt = partner.deactivatedAt();
        jpa.save(row);
        return partner;
    }

    private static Partner toDomain(PartnerJpa row) {
        return Partner.restore(row.id, row.companyId, row.type, row.name, row.document, row.phone, row.address,
                row.notes, row.active, row.createdAt, row.deactivatedAt);
    }
}
