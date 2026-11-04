package com.cityissues.mcp;

import com.cityissues.events.Crew;
import com.cityissues.events.Severity;
import com.cityissues.mcp.ToolDtos.Candidate;
import com.cityissues.mcp.ToolDtos.Created;
import com.cityissues.mcp.ToolDtos.CrewLoad;
import com.cityissues.mcp.ToolDtos.Nearby;
import com.cityissues.mcp.ToolDtos.NearbyHit;
import com.cityissues.mcp.ToolDtos.NewReport;
import com.cityissues.mcp.ToolDtos.Proposal;
import com.cityissues.mcp.ToolDtos.Report;
import com.cityissues.mcp.ToolDtos.ReportInfo;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The six MCP tools. Reads go to the Dashboard (read model); proposals go to the Report Service.
 * This server never writes a database itself, and a proposal changes nothing until an admin approves it.
 */
@Component
class CityTools {

    private static final ParameterizedTypeReference<List<Report>> REPORTS = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<NearbyHit>> NEARBY = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<Proposal>> PROPOSALS = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<CrewLoad>> CREWS = new ParameterizedTypeReference<>() { };
    private static final int DEFAULT_RADIUS_M = 100;

    private final RestClient report;
    private final RestClient dashboard;
    private final ServiceCalls calls;

    CityTools(@Qualifier("reportClient") RestClient report, @Qualifier("dashboardClient") RestClient dashboard,
              ServiceCalls calls) {
        this.report = report;
        this.dashboard = dashboard;
        this.calls = calls;
    }

    // ---------- read tools ----------

    @McpTool(name = "list_new_reports", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true), description = """
            Reports that still need triage: status NEW and not part of any pending proposal.
            Each report lists its possible duplicates in 'nearby': open reports of the same type within 100 m, \
            with their distance in metres.""")
    List<NewReport> listNewReports(
            @McpToolParam(required = false, description = "Optional ISO-8601 instant; only reports created at or after it")
            String since) {
        List<Report> fresh = calls.call("dashboard-service", () -> dashboard.get()
                .uri(b -> {
                    b.path("/api/reports").queryParam("status", "NEW");
                    if (since != null && !since.isBlank()) {
                        b.queryParam("since", since.strip());
                    }
                    return b.build();
                })
                .retrieve().body(REPORTS));
        Set<Long> inPending = pendingReportIds();
        return fresh.stream()
                .filter(r -> !inPending.contains(r.id()))
                .map(r -> new NewReport(r.id(), r.issueType(), r.suggestedCrew(), r.severity(),
                        ToolDtos.trim(r.description()), r.createdAt(),
                        nearbyHits(r.id(), DEFAULT_RADIUS_M, true).stream()
                                .map(h -> new Candidate(h.report().id(), h.report().status(), h.distanceM()))
                                .toList()))
                .toList();
    }

    @McpTool(name = "find_nearby_reports", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true), description = """
            Open reports near the given report, nearest first, with distance in metres. \
            Use it for a wider radius or to look across issue types.""")
    List<Nearby> findNearbyReports(
            @McpToolParam(required = true, description = "Id of the report to search around") long reportId,
            @McpToolParam(required = false, description = "Search radius in metres, 1-2000 (default 100)") Integer radiusM,
            @McpToolParam(required = false, description = "Only the same issue type (default true)") Boolean sameType) {
        int radius = radiusM == null ? DEFAULT_RADIUS_M : radiusM;
        return nearbyHits(reportId, radius, sameType == null || sameType).stream()
                .map(h -> new Nearby(h.report().id(), h.report().issueType(), h.report().status(), h.report().crew(),
                        h.distanceM(), ToolDtos.trim(h.report().description())))
                .toList();
    }

    @McpTool(name = "get_report", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true), description = "One report with its type, description, severity, status and crew.")
    ReportInfo getReport(@McpToolParam(required = true, description = "Report id") long reportId) {
        return ReportInfo.of(calls.call("dashboard-service",
                () -> dashboard.get().uri("/api/reports/{id}", reportId).retrieve().body(Report.class)));
    }

    @McpTool(name = "get_crew_load", annotations = @McpTool.McpAnnotations(readOnlyHint = true, destructiveHint = false, idempotentHint = true), description = """
            Workload per crew (ROADS, LIGHTING, SANITATION): open assigned reports in total and per priority, \
            plus NEW reports waiting for that crew.""")
    List<CrewLoad> getCrewLoad() {
        return calls.call("dashboard-service",
                () -> dashboard.get().uri("/api/crews/load").retrieve().body(CREWS));
    }

    // ---------- propose tools (pending until an admin approves) ----------

    @McpTool(name = "propose_merge", annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false), description = """
            Propose merging duplicate reports. The FIRST id is the report that is kept; the others are merged into it. \
            Creates a pending proposal for an admin; nothing changes until it is approved.""")
    Created proposeMerge(
            @McpToolParam(required = true, description = "At least two distinct report ids; the first one is kept")
            List<Long> reportIds,
            @McpToolParam(required = true, description = "One sentence for the admin explaining why these are duplicates")
            String reason) {
        if (reportIds == null || reportIds.stream().distinct().count() < 2) {
            throw new ToolException("propose_merge needs at least two different report ids.");
        }
        Map<String, Object> body = Map.of("reportIds", reportIds, "reason", reason);
        return created(calls.call("report-service", () -> report.post().uri("/api/proposals/merge")
                .body(body).retrieve().body(Proposal.class)));
    }

    @McpTool(name = "propose_dispatch", annotations = @McpTool.McpAnnotations(readOnlyHint = false, destructiveHint = false, idempotentHint = false), description = """
            Propose sending a crew to a report, with a priority and optionally a severity. \
            Creates a pending proposal for an admin; nothing changes until it is approved.""")
    Created proposeDispatch(
            @McpToolParam(required = true, description = "Report id") long reportId,
            @McpToolParam(required = true, description = "ROADS, LIGHTING or SANITATION") String crew,
            @McpToolParam(required = true, description = "1 = urgent (danger), 2 = soon, 3 = low (cosmetic)") int priority,
            @McpToolParam(required = false, description = "LOW, MEDIUM or HIGH. New reports have no severity yet, so always set it; the admin may change it")
            String severity,
            @McpToolParam(required = true, description = "One sentence for the admin explaining the choice") String reason) {
        Crew c = parse(Crew.class, crew, "crew");
        Severity s = severity == null || severity.isBlank() ? null : parse(Severity.class, severity, "severity");
        if (priority < 1 || priority > 3) {
            throw new ToolException("priority must be 1, 2 or 3 (got " + priority + ").");
        }
        Map<String, Object> body = new HashMap<>();
        body.put("reportId", reportId);
        body.put("crew", c.name());
        body.put("priority", priority);
        body.put("severity", s == null ? null : s.name());
        body.put("reason", reason);
        return created(calls.call("report-service", () -> report.post().uri("/api/proposals/dispatch")
                .body(body).retrieve().body(Proposal.class)));
    }

    // ---------- helpers ----------

    private List<NearbyHit> nearbyHits(long reportId, int radiusM, boolean sameType) {
        return calls.call("dashboard-service", () -> dashboard.get()
                .uri(b -> b.path("/api/reports/{id}/nearby")
                        .queryParam("radiusM", radiusM)
                        .queryParam("sameType", sameType)
                        .queryParam("openOnly", true)
                        .build(reportId))
                .retrieve().body(NEARBY));
    }

    private Set<Long> pendingReportIds() {
        List<Proposal> pending = calls.call("report-service",
                () -> report.get().uri("/api/proposals?status=PENDING").retrieve().body(PROPOSALS));
        return pending.stream().flatMap(p -> p.reportIds().stream()).collect(Collectors.toSet());
    }

    private static Created created(Proposal p) {
        return new Created(p.id(), p.kind(), p.reportIds());
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new ToolException(field + " must be one of " + Arrays.toString(type.getEnumConstants())
                    + " (got '" + value + "').");
        }
    }
}
