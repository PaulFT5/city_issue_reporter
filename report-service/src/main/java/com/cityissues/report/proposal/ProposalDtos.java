package com.cityissues.report.proposal;

import com.cityissues.events.Crew;
import com.cityissues.events.Severity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

final class ProposalDtos {
    private ProposalDtos() {
    }

    record MergeRequest(
            @Schema(description = "At least two report ids; the first one is kept, the others are merged into it")
            @NotNull @Size(min = 2) List<@NotNull Long> reportIds,
            @NotBlank @Size(max = 1000) String reason) {
    }

    record DispatchRequest(
            @NotNull Long reportId,
            @NotNull Crew crew,
            @Schema(description = "1 = urgent, 3 = low") @NotNull @Min(1) @Max(3) Integer priority,
            @Schema(description = "Optional: sets the report's severity on approval; omit to keep the current one")
            Severity severity,
            @NotBlank @Size(max = 1000) String reason) {
    }

    /** Optional admin changes when approving a dispatch; null fields keep the AI's proposal. */
    record ApproveRequest(
            @Schema(description = "Admin's severity; overrides the proposed one") Severity severity,
            @Schema(description = "Admin's priority 1-3; overrides the proposed one") @Min(1) @Max(3) Integer priority) {
    }

    record ProposalDto(
            long id,
            Proposal.Kind kind,
            List<Long> reportIds,
            Crew crew,
            Integer priority,
            Severity severity,
            String reason,
            Proposal.Status status,
            Instant createdAt,
            Instant decidedAt) {

        static ProposalDto of(Proposal p) {
            return new ProposalDto(p.getId(), p.getKind(), List.copyOf(p.getReportIds()), p.getCrew(),
                    p.getPriority(), p.getSeverity(), p.getReason(), p.getStatus(), p.getCreatedAt(), p.getDecidedAt());
        }
    }
}
