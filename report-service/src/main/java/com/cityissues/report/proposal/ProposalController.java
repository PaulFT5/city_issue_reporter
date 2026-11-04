package com.cityissues.report.proposal;

import com.cityissues.report.proposal.ProposalDtos.ApproveRequest;
import com.cityissues.report.proposal.ProposalDtos.DispatchRequest;
import com.cityissues.report.proposal.ProposalDtos.MergeRequest;
import com.cityissues.report.proposal.ProposalDtos.ProposalDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/proposals")
@Tag(name = "Proposals", description = "Merges and dispatches suggested by the triage agent; an admin approves or rejects them")
class ProposalController {

    private final ProposalService service;

    ProposalController(ProposalService service) {
        this.service = service;
    }

    @PostMapping("/merge")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Propose merging duplicate reports", description = "Creates a PENDING proposal.")
    ProposalDto proposeMerge(@Valid @RequestBody MergeRequest request) {
        return service.proposeMerge(request);
    }

    @PostMapping("/dispatch")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Propose a crew and priority for a report", description = "Creates a PENDING proposal.")
    ProposalDto proposeDispatch(@Valid @RequestBody DispatchRequest request) {
        return service.proposeDispatch(request);
    }

    @GetMapping
    @Operation(summary = "List proposals", description = "Optional status filter, e.g. PENDING for the admin tab.")
    List<ProposalDto> list(@RequestParam(required = false) Proposal.Status status) {
        return service.list(status);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a proposal",
            description = "Applies the merge or dispatch and publishes the event. For a dispatch the admin may send "
                    + "a different severity and/or priority; the proposal records the values that were applied.")
    ProposalDto approve(@PathVariable long id, @Valid @RequestBody(required = false) ApproveRequest changes) {
        return service.approve(id, changes);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a proposal")
    ProposalDto reject(@PathVariable long id) {
        return service.reject(id);
    }
}
