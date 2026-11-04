package com.cityissues.mcp;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.util.List;

/** Service responses (read side) and the compact shapes the tools return to the LLM. */
final class ToolDtos {
    private ToolDtos() {
    }

    // ---- service responses ----

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Report(long id, String issueType, String suggestedCrew, String description, double lat, double lon,
                  String severity, String status, String crew, Integer priority, Long mergedIntoId,
                  String photoUrl, Instant createdAt) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NearbyHit(Report report, long distanceM) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Proposal(long id, String kind, List<Long> reportIds, String status) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CrewLoad(String crew, long assigned, long priority1, long priority2, long priority3, long waitingNew) {
    }

    // ---- tool results ----

    /** A possible duplicate of a new report: same type, open, within the radius. */
    record Candidate(long id, String status, long distanceM) {
    }

    record NewReport(long id, String type, String suggestedCrew, String severity, String description,
                     Instant createdAt, List<Candidate> nearby) {
    }

    record Nearby(long id, String type, String status, String crew, long distanceM, String description) {
    }

    record ReportInfo(long id, String type, String suggestedCrew, String description, String severity, String status,
                      String crew, Integer priority, Long mergedIntoId, Instant createdAt, boolean hasPhoto) {

        static ReportInfo of(Report r) {
            return new ReportInfo(r.id(), r.issueType(), r.suggestedCrew(), trim(r.description()), r.severity(),
                    r.status(), r.crew(), r.priority(), r.mergedIntoId(), r.createdAt(), r.photoUrl() != null);
        }
    }

    record Created(long proposalId, String kind, List<Long> reportIds) {
    }

    /** Long descriptions cost tokens and add nothing for triage. */
    static String trim(String s) {
        return s == null || s.length() <= 300 ? s : s.substring(0, 297) + "...";
    }
}
