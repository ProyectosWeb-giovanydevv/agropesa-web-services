package pe.agropesa.partners.application;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agropesa.partners.domain.Partner;
import pe.agropesa.partners.domain.PartnerRepository;
import pe.agropesa.partners.domain.PartnerType;
import pe.agropesa.shared.application.CurrentUser;
import pe.agropesa.shared.domain.ConflictException;
import pe.agropesa.shared.domain.NotFoundException;

/**
 * Use cases of suppliers, buyers and factories (same logic, different type). It also publishes a small
 * read API (Open Host Service) for other contexts: {@link #info}, {@link #infos} and {@link #countActive}.
 */
@Service
public class PartnerService {

    private final PartnerRepository repository;
    private final CurrentUser currentUser;
    private final Clock clock;

    /** Creates the service with its ports. */
    public PartnerService(PartnerRepository repository, CurrentUser currentUser, Clock clock) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    /** Contact data typed by the user. */
    public record PartnerCommand(String name, String document, String phone, String address, String notes) {
    }

    /**
     * Partner as shown to the client.
     *
     * @param id            partner id
     * @param type          commercial role
     * @param name          name
     * @param document      document, or {@code null}
     * @param phone         phone, or {@code null}
     * @param address       address, or {@code null}
     * @param notes         notes, or {@code null}
     * @param active        {@code false} when deactivated
     * @param createdAt     creation time
     * @param deactivatedAt deactivation time, or {@code null}
     */
    public record PartnerDto(UUID id, PartnerType type, String name, String document, String phone, String address,
                             String notes, boolean active, LocalDateTime createdAt, LocalDateTime deactivatedAt) {

        static PartnerDto from(Partner p) {
            return new PartnerDto(p.id(), p.type(), p.name(), p.document(), p.phone(), p.address(), p.notes(),
                    p.active(), p.createdAt(), p.deactivatedAt());
        }
    }

    /**
     * Minimal view for other contexts (consumed by their anti-corruption layers).
     *
     * @param id       partner id
     * @param type     commercial role
     * @param name     name
     * @param document document, or {@code null}
     * @param phone    phone, or {@code null}
     * @param active   {@code false} when deactivated
     */
    public record PartnerInfo(UUID id, PartnerType type, String name, String document, String phone, boolean active) {

        static PartnerInfo from(Partner p) {
            return new PartnerInfo(p.id(), p.type(), p.name(), p.document(), p.phone(), p.active());
        }
    }

    /**
     * @param type   commercial role
     * @param active {@code null} for all, otherwise only active or only deactivated
     * @param text   optional search text
     * @return matching partners of the current company
     */
    @Transactional(readOnly = true)
    public List<PartnerDto> list(PartnerType type, Boolean active, String text) {
        return repository.search(currentUser.companyId(), type, active, text).stream().map(PartnerDto::from).toList();
    }

    /** @return one partner of the current company */
    @Transactional(readOnly = true)
    public PartnerDto get(PartnerType type, UUID id) {
        return PartnerDto.from(load(type, id));
    }

    /** @return the new partner */
    @Transactional
    public PartnerDto register(PartnerType type, PartnerCommand command) {
        Partner partner = Partner.register(currentUser.companyId(), type, command.name(), command.document(),
                command.phone(), command.address(), command.notes(), LocalDateTime.now(clock));
        checkDocumentIsFree(partner, null);
        return PartnerDto.from(repository.save(partner));
    }

    /** @return the updated partner */
    @Transactional
    public PartnerDto update(PartnerType type, UUID id, PartnerCommand command) {
        Partner partner = load(type, id);
        partner.update(command.name(), command.document(), command.phone(), command.address(), command.notes());
        checkDocumentIsFree(partner, id);
        return PartnerDto.from(repository.save(partner));
    }

    /** @return the deactivated partner */
    @Transactional
    public PartnerDto deactivate(PartnerType type, UUID id) {
        Partner partner = load(type, id);
        partner.deactivate(LocalDateTime.now(clock));
        return PartnerDto.from(repository.save(partner));
    }

    /** @return the reactivated partner */
    @Transactional
    public PartnerDto reactivate(PartnerType type, UUID id) {
        Partner partner = load(type, id);
        partner.reactivate();
        return PartnerDto.from(repository.save(partner));
    }

    /**
     * Published API for other contexts.
     *
     * @return the partner with that id, whatever its type
     */
    @Transactional(readOnly = true)
    public Optional<PartnerInfo> info(UUID companyId, UUID id) {
        return repository.findByIdAnyType(companyId, id).map(PartnerInfo::from);
    }

    /**
     * Published API for other contexts.
     *
     * @return the partners with those ids, indexed by id
     */
    @Transactional(readOnly = true)
    public Map<UUID, PartnerInfo> infos(UUID companyId, Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return repository.findByIds(companyId, ids).stream().map(PartnerInfo::from)
                .collect(Collectors.toMap(PartnerInfo::id, Function.identity()));
    }

    /**
     * Published API for other contexts.
     *
     * @return number of active partners of that type
     */
    @Transactional(readOnly = true)
    public long countActive(UUID companyId, PartnerType type) {
        return repository.search(companyId, type, true, null).size();
    }

    private void checkDocumentIsFree(Partner partner, UUID excludeId) {
        if (partner.document() != null
                && repository.existsDocument(partner.companyId(), partner.type(), partner.document(), excludeId)) {
            throw new ConflictException("DUPLICATE_DOCUMENT",
                    "Ese documento ya está registrado en otro contacto del mismo tipo");
        }
    }

    private Partner load(PartnerType type, UUID id) {
        return repository.findById(currentUser.companyId(), type, id)
                .orElseThrow(() -> new NotFoundException(type.name(), type.labelWithArticle(), id));
    }
}
