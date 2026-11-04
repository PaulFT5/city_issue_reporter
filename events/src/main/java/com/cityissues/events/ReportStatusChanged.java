package com.cityissues.events;

import java.time.Instant;
import java.util.UUID;

/** Status change that is not covered by a more specific event (e.g. marked FIXED). */
public record ReportStatusChanged(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        ReportStatus oldStatus,
        ReportStatus newStatus) implements CityEvent {
}
