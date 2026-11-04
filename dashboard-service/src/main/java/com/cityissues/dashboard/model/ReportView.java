package com.cityissues.dashboard.model;

import com.cityissues.events.Crew;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportCreated;
import com.cityissues.events.ReportStatus;
import com.cityissues.events.Severity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.time.Instant;

/** Read-only copy of a report, built only from events. */
@Entity
@Table(name = "report_view", indexes = {@Index(columnList = "lat, lon"), @Index(columnList = "createdAt")})
public class ReportView {

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    private IssueType issueType;

    private String description;
    private double lat;
    private double lon;

    @Enumerated(EnumType.STRING)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    private ReportStatus status;

    @Enumerated(EnumType.STRING)
    private Crew crew;

    private Integer priority;
    private Long mergedIntoId;
    private String photoUrl;
    private Instant createdAt;

    protected ReportView() {
    }

    public static ReportView from(ReportCreated e) {
        ReportView v = new ReportView();
        v.id = e.reportId();
        v.issueType = e.issueType();
        v.description = e.description();
        v.lat = e.lat();
        v.lon = e.lon();
        v.severity = e.severity();
        v.status = ReportStatus.NEW;
        v.photoUrl = e.photoUrl();
        v.createdAt = e.createdAt();
        return v;
    }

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

    public void setStatus(ReportStatus status) {
        this.status = status;
    }

    public Long getId() { return id; }
    public IssueType getIssueType() { return issueType; }
    public String getDescription() { return description; }
    public double getLat() { return lat; }
    public double getLon() { return lon; }
    public Severity getSeverity() { return severity; }
    public ReportStatus getStatus() { return status; }
    public Crew getCrew() { return crew; }
    public Integer getPriority() { return priority; }
    public Long getMergedIntoId() { return mergedIntoId; }
    public String getPhotoUrl() { return photoUrl; }
    public Instant getCreatedAt() { return createdAt; }
}
