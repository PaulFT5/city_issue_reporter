package com.cityissues.report.proposal;

import com.cityissues.events.Crew;
import com.cityissues.events.Severity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * A change suggested by the triage agent. It does nothing until an admin approves it.
 * MERGE: the first report id is kept, the others are merged into it. DISPATCH: one report id.
 */
@Entity
public class Proposal {

    public enum Kind { MERGE, DISPATCH }

    public enum Status { PENDING, APPROVED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private Kind kind;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "proposal_report", joinColumns = @JoinColumn(name = "proposal_id"))
    @OrderColumn(name = "position")
    @Column(name = "report_id")
    private List<Long> reportIds = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    private Crew crew;

    private Integer priority;

    @Enumerated(EnumType.STRING)
    private Severity severity;
    private String reason;

    @Enumerated(EnumType.STRING)
    private Status status;

    private Instant createdAt;
    private Instant decidedAt;

    protected Proposal() {
    }

    private Proposal(Kind kind, List<Long> reportIds, Crew crew, Integer priority, Severity severity, String reason) {
        this.kind = kind;
        this.reportIds = new ArrayList<>(reportIds);
        this.crew = crew;
        this.priority = priority;
        this.severity = severity;
        this.reason = reason;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
    }

    static Proposal merge(List<Long> reportIds, String reason) {
        return new Proposal(Kind.MERGE, reportIds, null, null, null, reason);
    }

    static Proposal dispatch(long reportId, Crew crew, int priority, Severity severity, String reason) {
        return new Proposal(Kind.DISPATCH, List.of(reportId), crew, priority, severity, reason);
    }

    void decide(Status decision) {
        this.status = decision;
        this.decidedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Kind getKind() { return kind; }
    public List<Long> getReportIds() { return reportIds; }
    public Crew getCrew() { return crew; }
    public Integer getPriority() { return priority; }
    public Severity getSeverity() { return severity; }

    /** Admin's changes at approval time (null keeps the proposed value). */
    void adjust(Severity severity, Integer priority) {
        if (severity != null) this.severity = severity;
        if (priority != null) this.priority = priority;
    }
    public String getReason() { return reason; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
}
