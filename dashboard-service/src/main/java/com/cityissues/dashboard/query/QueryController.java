package com.cityissues.dashboard.query;

import com.cityissues.dashboard.consumer.ReplayStatus;
import com.cityissues.dashboard.model.ReportDto;
import com.cityissues.dashboard.query.QueryService.CrewLoad;
import com.cityissues.dashboard.query.QueryService.NearbyReport;
import com.cityissues.dashboard.query.QueryService.Stats;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Dashboard", description = "Read-only queries over the copy built from Kafka events")
class QueryController {

    private final QueryService service;
    private final ReplayStatus replay;

    QueryController(QueryService service, ReplayStatus replay) {
        this.service = service;
        this.replay = replay;
    }

    @GetMapping("/reports")
    @Operation(summary = "List reports", description = "All filters are optional. Sorted by id.")
    List<ReportDto> list(@RequestParam(required = false) ReportStatus status,
                         @RequestParam(required = false) IssueType issueType,
                         @Parameter(description = "ISO-8601 instant, e.g. 2026-11-03T00:00:00Z")
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                         Instant since) {
        return service.list(status, issueType, since);
    }

    @GetMapping("/reports/{id}")
    @Operation(summary = "Get one report")
    ReportDto get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping("/reports/{id}/nearby")
    @Operation(summary = "Reports near a report (duplicate candidates)",
            description = "Nearest first, with the distance in metres. The report itself is never included.")
    List<NearbyReport> nearby(@PathVariable long id,
                              @Parameter(description = "Search radius in metres (1-2000)")
                              @RequestParam(defaultValue = "200") @Min(1) @Max(2000) int radiusM,
                              @Parameter(description = "Only reports of the same issue type")
                              @RequestParam(defaultValue = "true") boolean sameType,
                              @Parameter(description = "Only NEW or ASSIGNED reports")
                              @RequestParam(defaultValue = "true") boolean openOnly) {
        return service.nearby(id, radiusM, sameType, openOnly);
    }

    @GetMapping("/crews/load")
    @Operation(summary = "Workload per crew",
            description = "Assigned reports (total and per priority) and NEW reports whose type normally goes to the crew.")
    List<CrewLoad> crewLoad() {
        return service.crewLoad();
    }

    @GetMapping("/stats")
    @Operation(summary = "City statistics", description = "Counts by status and type; reports created today and yesterday (Timișoara time).")
    Stats stats() {
        return service.stats();
    }

    @GetMapping("/replay-status")
    @Operation(summary = "Replay progress", description = "Events applied since this process started; shows the rebuild after a restart.")
    ReplayStatus.Snapshot replayStatus() {
        return replay.snapshot();
    }
}
