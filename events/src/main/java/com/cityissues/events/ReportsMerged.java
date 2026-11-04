package com.cityissues.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** reportId is the report that is kept; every id in mergedReportIds is now MERGED into it. */
public record ReportsMerged(
        UUID eventId,
        Instant occurredAt,
        long reportId,
        List<Long> mergedReportIds,
        String reason) implements CityEvent {
}
