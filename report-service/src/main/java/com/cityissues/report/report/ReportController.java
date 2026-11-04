package com.cityissues.report.report;

import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import com.cityissues.report.photo.PhotoStorage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports", description = "Citizen reports of city problems in Timișoara")
class ReportController {

    private final ReportService service;
    private final PhotoStorage photos;

    ReportController(ReportService service, PhotoStorage photos) {
        this.service = service;
        this.photos = photos;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a report",
            description = "The pin must be inside Timișoara. Optional JPEG/PNG/WebP photo, at most 5 MB.")
    ReportDto create(@RequestParam IssueType issueType,
                     @RequestParam @NotBlank @Size(max = 1000) String description,
                     @RequestParam double lat,
                     @RequestParam double lon,
                     @RequestPart(required = false) MultipartFile photo) {
        return service.create(issueType, description, lat, lon, photo, Instant.now());
    }

    @GetMapping
    @Operation(summary = "List reports", description = "All filters are optional. Sorted by id.")
    List<ReportDto> list(@RequestParam(required = false) ReportStatus status,
                         @RequestParam(required = false) IssueType issueType,
                         @Parameter(description = "ISO-8601 instant, e.g. 2026-11-03T00:00:00Z")
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                         Instant since) {
        return service.list(status, issueType, since);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one report")
    ReportDto get(@PathVariable long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/photo")
    @Operation(summary = "Get the report's photo")
    ResponseEntity<Resource> photo(@PathVariable long id) {
        String path = service.photoPath(id);
        return ResponseEntity.ok().contentType(PhotoStorage.mediaType(path)).body(photos.load(path));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a report (admin)",
            description = "Removes the report and its photo and publishes ReportDeleted. 409 if the report is part of a proposal or other reports were merged into it.")
    void delete(@PathVariable long id) {
        service.delete(id);
    }

    @PostMapping("/{id}/fixed")
    @Operation(summary = "Mark a report as fixed (admin)")
    ReportDto markFixed(@PathVariable long id) {
        return service.markFixed(id);
    }
}
