package pe.agropesa.partners.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import pe.agropesa.partners.domain.PartnerType;

/** Spring Data repository of {@link PartnerJpa}. */
interface SpringDataPartners extends JpaRepository<PartnerJpa, UUID> {

    Optional<PartnerJpa> findByIdAndCompanyIdAndType(UUID id, UUID companyId, PartnerType type);

    Optional<PartnerJpa> findByIdAndCompanyId(UUID id, UUID companyId);

    List<PartnerJpa> findByCompanyIdAndIdIn(UUID companyId, Collection<UUID> ids);

    @Query("select p from PartnerJpa p where p.companyId = :companyId and p.type = :type "
            + "and (:active is null or p.active = :active) "
            + "and (:pattern is null or lower(p.name) like :pattern or p.document like :pattern) "
            + "order by p.active desc, lower(p.name) asc")
    List<PartnerJpa> search(UUID companyId, PartnerType type, Boolean active, String pattern);

    @Query("select count(p) > 0 from PartnerJpa p where p.companyId = :companyId and p.type = :type "
            + "and p.document = :document and (:excludeId is null or p.id <> :excludeId)")
    boolean existsDocument(UUID companyId, PartnerType type, String document, UUID excludeId);
}
