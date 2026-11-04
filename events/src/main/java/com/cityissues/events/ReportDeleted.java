package com.cityissues.events;

import java.time.Instant;
import java.util.UUID;

/** An admin removed the report (e.g. a test or spam report). It disappears from every read model. */
public record ReportDeleted(
        UUID eventId,
        Instant occurredAt,
        long reportId) implements CityEvent {
}
