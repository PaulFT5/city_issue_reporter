package com.cityissues.report.report;

import com.cityissues.events.Crew;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import com.cityissues.events.Severity;

import java.time.Instant;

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

    static ReportDto of(Report r) {
        return new ReportDto(r.getId(), r.getIssueType(), r.getIssueType().defaultCrew(), r.getDescription(),
                r.getLat(), r.getLon(), r.getSeverity(), r.getStatus(), r.getCrew(), r.getPriority(),
                r.getMergedIntoId(), photoUrl(r), r.getCreatedAt());
    }

    static String photoUrl(Report r) {
        return r.getPhotoPath() == null ? null : "/api/reports/" + r.getId() + "/photo";
    }
}
