package pe.agropesa.accounts.domain;

import java.time.Instant;
import java.util.UUID;
import pe.agropesa.shared.domain.DomainEvent;

/**
 * Domain event: a new company was created. The catalog listens to it to create the default product.
 *
 * @param companyId  id of the new company
 * @param occurredAt when it happened
 */
public record CompanyRegistered(UUID companyId, Instant occurredAt) implements DomainEvent {
}
