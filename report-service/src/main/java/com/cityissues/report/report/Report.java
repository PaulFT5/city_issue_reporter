package com.cityissues.report.report;

import com.cityissues.events.Crew;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import com.cityissues.events.Severity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Entity
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private IssueType issueType;

    private String description;
    private double lat;
    private double lon;
    private String photoPath;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    private Crew crew;

    private Integer priority;
    private Long mergedIntoId;
    private Instant createdAt;

    protected Report() {
    }

    Report(IssueType issueType, String description, double lat, double lon, String photoPath, Instant createdAt,
           Severity severity) {
        this.issueType = issueType;
        this.description = description;
        this.lat = lat;
        this.lon = lon;
        this.photoPath = photoPath;
        this.severity = severity; // null until triage: the AI proposes one, an admin approves it
        this.status = ReportStatus.NEW;
        // Postgres keeps microseconds; truncate so the DB and the published event agree exactly
        this.createdAt = createdAt.truncatedTo(ChronoUnit.MICROS);
    }

    /** Still open: not fixed and not merged into another report. */
    public boolean isOpen() {
        return status == ReportStatus.NEW || status == ReportStatus.ASSIGNED;
    }

    public void assign(Crew crew, int priority, Severity severity) {
        this.crew = crew;
        this.priority = priority;
        if (severity != null) this.severity = severity;
        this.status = ReportStatus.ASSIGNED;
    }

    public void mergeInto(long keptReportId) {
        this.mergedIntoId = keptReportId;
        this.status = ReportStatus.MERGED;
    }

    void markFixed() {
        this.status = ReportStatus.FIXED;
    }

    public Long getId() { return id; }
    public IssueType getIssueType() { return issueType; }
    public String getDescription() { return description; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public String getPhotoPath() { return photoPath; }
    public Severity getSeverity() { return severity; }
    public ReportStatus getStatus() { return status; }
    public Crew getCrew() { return crew; }
    public Integer getPriority() { return priority; }
    public Long getMergedIntoId() { return mergedIntoId; }
    public Instant getCreatedAt() { return createdAt; }
}
