package com.cityissues.agent;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Triage", description = "Run the AI triage on demand and read what it did")
class RunController {

    private final TriageService triage;
    private final RunLog runs;

    RunController(TriageService triage, RunLog runs) {
        this.triage = triage;
        this.runs = runs;
    }

    @PostMapping("/run")
    @Operation(summary = "Run triage now",
            description = "Starts a triage run in the background on every NEW report that is not already in a pending "
                    + "proposal, and returns at once. Poll GET /api/runs/latest for progress. The run only creates "
                    + "pending proposals; an admin approves or rejects them.")
    @ApiResponse(responseCode = "202", description = "Run started")
    @ApiResponse(responseCode = "409", description = "A run is already in progress")
    @ApiResponse(responseCode = "503", description = "GEMINI_API_KEY is not set")
    ResponseEntity<TriageRun> run() {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(triage.start(TriageRun.Trigger.MANUAL));
    }

    @GetMapping("/runs/latest")
    @Operation(summary = "The most recent run", description = "204 if no run has happened since the agent started.")
    ResponseEntity<TriageRun> latest() {
        return runs.latest().map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @GetMapping("/runs")
    @Operation(summary = "Recent runs, newest first (kept in memory, last 10)")
    List<TriageRun> all() {
        return runs.all();
    }
}
