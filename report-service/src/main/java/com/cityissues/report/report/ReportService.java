package com.cityissues.report.report;

import com.cityissues.events.IssueType;
import com.cityissues.events.ReportCreated;
import com.cityissues.events.ReportDeleted;
import com.cityissues.events.ReportStatus;
import com.cityissues.events.ReportStatusChanged;
import com.cityissues.events.Severity;
import com.cityissues.report.photo.PhotoStorage;
import com.cityissues.report.web.Errors;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {

    private final ReportRepository reports;
    private final PhotoStorage photos;
    private final ApplicationEventPublisher events;

    ReportService(ReportRepository reports, PhotoStorage photos, ApplicationEventPublisher events) {
        this.reports = reports;
        this.photos = photos;
        this.events = events;
    }

    /** A citizen's report. It has no severity until triage. */
    @Transactional
    public ReportDto create(IssueType type, String description, double lat, double lon,
                            MultipartFile photo, Instant createdAt) {
        checkInCity(lat, lon);
        String photoPath = (photo == null || photo.isEmpty()) ? null : photos.save(photo);
        return store(type, description, lat, lon, photoPath, createdAt, null);
    }

    /**
     * Seed only: demo reports with a bundled photo. createdAt is a parameter so the seed can be spread
     * over the previous day.
     */
    @Transactional
    public ReportDto createSeed(IssueType type, String description, double lat, double lon,
                                byte[] photo, Instant createdAt) {
        checkInCity(lat, lon);
        String photoPath = photo == null ? null : photos.save(photo);
        return store(type, description, lat, lon, photoPath, createdAt, null);
    }

    private static void checkInCity(double lat, double lon) {
        if (!Timisoara.contains(lat, lon)) {
            throw Errors.badRequest("The pin must be inside Timișoara");
        }
    }

    private ReportDto store(IssueType type, String description, double lat, double lon, String photoPath,
                            Instant createdAt, Severity severity) {
        Report r = reports.save(new Report(type, description.strip(), lat, lon, photoPath, createdAt, severity));
        events.publishEvent(new ReportCreated(UUID.randomUUID(), Instant.now(), r.getId(), r.getIssueType(),
                r.getDescription(), r.getLat(), r.getLon(), r.getSeverity(), ReportDto.photoUrl(r),
                r.getCreatedAt()));
        return ReportDto.of(r);
    }

    @Transactional(readOnly = true)
    public List<ReportDto> list(ReportStatus status, IssueType type, Instant since) {
        Specification<Report> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (status != null) where.add(cb.equal(root.get("status"), status));
            if (type != null) where.add(cb.equal(root.get("issueType"), type));
            if (since != null) where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), since));
            return cb.and(where.toArray(Predicate[]::new));
        };
        return reports.findAll(filter, Sort.by("id")).stream().map(ReportDto::of).toList();
    }

    @Transactional(readOnly = true)
    public ReportDto get(long id) {
        return ReportDto.of(find(id));
    }

    @Transactional(readOnly = true)
    public String photoPath(long id) {
        String path = find(id).getPhotoPath();
        if (path == null) {
            throw Errors.notFound("Photo");
        }
        return path;
    }

    /**
     * Admin removal of a report and its photo. Refused (409) when the report is part of a proposal
     * or other reports were merged into it, so the history stays consistent.
     */
    @Transactional
    public void delete(long id) {
        Report r = find(id);
        if (reports.existsByMergedIntoId(id)) {
            throw Errors.conflict("Other reports are merged into this report");
        }
        if (reports.countProposalLinks(id) > 0) {
            throw Errors.conflict("The report is part of a proposal");
        }
        String photo = r.getPhotoPath();
        reports.delete(r);
        events.publishEvent(new ReportDeleted(UUID.randomUUID(), Instant.now(), id));
        if (photo != null) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            photos.delete(photo);
                        }
                    });
        }
    }

    @Transactional
    public ReportDto markFixed(long id) {
        Report r = find(id);
        if (!r.isOpen()) {
            throw Errors.conflict("Only NEW or ASSIGNED reports can be marked fixed (status is " + r.getStatus() + ")");
        }
        ReportStatus old = r.getStatus();
        r.markFixed();
        events.publishEvent(new ReportStatusChanged(UUID.randomUUID(), Instant.now(), r.getId(), old, r.getStatus()));
        return ReportDto.of(r);
    }

    public long count() {
        return reports.count();
    }

    private Report find(long id) {
        return reports.findById(id).orElseThrow(() -> Errors.notFound("Report " + id));
    }
}
