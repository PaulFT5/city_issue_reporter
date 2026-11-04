package com.cityissues.events;

import java.time.Instant;
import java.util.UUID;

/** A citizen submitted a report. photoUrl is relative to the Report Service, or null. */
public record ReportCreated(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        IssueType issueType,
        String description,
        double lat,
        double lon,
        Severity severity,
        String photoUrl,
        Instant createdAt) implements CityEvent {
}
