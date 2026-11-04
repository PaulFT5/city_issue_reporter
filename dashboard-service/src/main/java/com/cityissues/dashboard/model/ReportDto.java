package com.cityissues.dashboard.model;

import com.cityissues.events.Crew;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import com.cityissues.events.Severity;

import java.time.Instant;

/** Same shape as the Report Service's report, so clients can use either. */
public record ReportDto(
        long id,
        IssueType issueType,
        Crew suggestedCrew,
        String description,
        double lat,
        double lon,
        Severity severity,
        ReportStatus status,
        Crew crew,
        Integer priority,
        Long mergedIntoId,
        String photoUrl,
        Instant createdAt) {

    public static ReportDto of(ReportView r) {
        return new ReportDto(r.getId(), r.getIssueType(), r.getIssueType().defaultCrew(), r.getDescription(),
                r.getLat(), r.getLon(), r.getSeverity(), r.getStatus(), r.getCrew(), r.getPriority(),
                r.getMergedIntoId(), r.getPhotoUrl(), r.getCreatedAt());
    }
}
