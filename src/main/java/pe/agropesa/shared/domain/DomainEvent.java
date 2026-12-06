package pe.agropesa.shared.domain;

import java.time.Instant;

/** Marker for domain events published between bounded contexts (Observer pattern). */
public interface DomainEvent {

    /** @return when the event happened */
    Instant occurredAt();
}
