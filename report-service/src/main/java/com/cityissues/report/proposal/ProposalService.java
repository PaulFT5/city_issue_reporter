package com.cityissues.report.proposal;

import com.cityissues.events.CrewAssigned;
import com.cityissues.events.ReportsMerged;
import com.cityissues.report.proposal.ProposalDtos.DispatchRequest;
import com.cityissues.report.proposal.ProposalDtos.MergeRequest;
import com.cityissues.report.proposal.ProposalDtos.ProposalDto;
import com.cityissues.report.report.Report;
import com.cityissues.report.report.ReportRepository;
import com.cityissues.report.web.Errors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
class ProposalService {

    private final ProposalRepository proposals;
    private final ReportRepository reports;
    private final ApplicationEventPublisher events;

    ProposalService(ProposalRepository proposals, ReportRepository reports, ApplicationEventPublisher events) {
        this.proposals = proposals;
        this.reports = reports;
        this.events = events;
    }

    @Transactional
    ProposalDto proposeMerge(MergeRequest req) {
        List<Long> ids = req.reportIds().stream().distinct().toList();
        if (ids.size() < 2) {
            throw Errors.badRequest("A merge needs at least two different reports");
        }
        openReports(ids);
        rejectIfPending(Proposal.Kind.MERGE, ids);
        return ProposalDto.of(proposals.save(Proposal.merge(ids, req.reason().strip())));
    }

    @Transactional
    ProposalDto proposeDispatch(DispatchRequest req) {
        openReports(List.of(req.reportId()));
        rejectIfPending(Proposal.Kind.DISPATCH, List.of(req.reportId()));
        return ProposalDto.of(proposals.save(
                Proposal.dispatch(req.reportId(), req.crew(), req.priority(), req.severity(), req.reason().strip())));
    }

    /** At most one pending proposal per report and kind, so repeated triage runs cannot pile up duplicates. */
    private void rejectIfPending(Proposal.Kind kind, List<Long> ids) {
        for (Proposal p : proposals.findPendingContaining(kind, ids)) {
            Long report = p.getReportIds().stream().filter(ids::contains).findFirst().orElse(null);
            throw Errors.conflict("Report " + report + " already has a pending " + kind + " proposal (#" + p.getId() + ")");
        }
    }

    @Transactional(readOnly = true)
    List<ProposalDto> list(Proposal.Status status) {
        List<Proposal> found = status == null ? proposals.findAllByOrderById() : proposals.findByStatusOrderById(status);
        return found.stream().map(ProposalDto::of).toList();
    }

    /** Applies the proposal. The reports are checked again, because they may have changed since it was made. */
    @Transactional
    ProposalDto approve(long id, ProposalDtos.ApproveRequest changes) {
        Proposal p = pending(id);
        List<Report> targets = openReports(p.getReportIds());
        switch (p.getKind()) {
            case MERGE -> {
                Report kept = targets.getFirst();
                List<Report> merged = targets.subList(1, targets.size());
                merged.forEach(r -> r.mergeInto(kept.getId()));
                events.publishEvent(new ReportsMerged(UUID.randomUUID(), Instant.now(), kept.getId(),
                        merged.stream().map(Report::getId).toList(), p.getReason()));
            }
            case DISPATCH -> {
                Report r = targets.getFirst();
                if (changes != null) p.adjust(changes.severity(), changes.priority());
                if (p.getSeverity() == null) {
                    throw Errors.badRequest("Choose a severity before approving this dispatch");
                }
                r.assign(p.getCrew(), p.getPriority(), p.getSeverity());
                events.publishEvent(new CrewAssigned(UUID.randomUUID(), Instant.now(), r.getId(),
                        p.getCrew(), p.getPriority(), p.getSeverity(), p.getReason()));
            }
        }
        p.decide(Proposal.Status.APPROVED);
        return ProposalDto.of(p);
    }

    @Transactional
    ProposalDto reject(long id) {
        Proposal p = pending(id);
        p.decide(Proposal.Status.REJECTED);
        return ProposalDto.of(p);
    }

    private Proposal pending(long id) {
        Proposal p = proposals.findById(id).orElseThrow(() -> Errors.notFound("Proposal " + id));
        if (p.getStatus() != Proposal.Status.PENDING) {
            throw Errors.conflict("Proposal " + id + " is already " + p.getStatus());
        }
        return p;
    }

    /** Loads the reports in the given order; each must exist and still be open. */
    private List<Report> openReports(List<Long> ids) {
        return ids.stream().map(rid -> {
            Report r = reports.findById(rid).orElseThrow(() -> Errors.notFound("Report " + rid));
            if (!r.isOpen()) {
                throw Errors.conflict("Report " + rid + " is " + r.getStatus());
            }
            return r;
        }).toList();
    }
}
