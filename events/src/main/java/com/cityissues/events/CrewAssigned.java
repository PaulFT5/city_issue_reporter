package com.cityissues.events;

import java.time.Instant;
import java.util.UUID;

/** The report is now ASSIGNED to the crew. priority: 1 (urgent) to 3 (low). */
public record CrewAssigned(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        Crew crew,
        int priority,
        String reason) implements CityEvent {
}
