package com.cityissues.dashboard.region;

import com.cityissues.dashboard.consumer.ReplayStatus;
import com.cityissues.dashboard.model.ReportViewRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Region", description = "Simulated regional server: the client pings every region and uses the fastest")
class RegionController {

    record Ping(String region, int delayMs, long reports, long eventsApplied) {
    }

    private final RegionSettings settings;
    private final ReportViewRepository reports;
    private final ReplayStatus replay;

    RegionController(RegionSettings settings, ReportViewRepository reports, ReplayStatus replay) {
        this.settings = settings;
        this.reports = reports;
        this.replay = replay;
    }

    @GetMapping("/ping")
    @Operation(summary = "Ping this region",
            description = "Answers after the region's simulated delay. The client measures the round trip "
                    + "to pick the closest region. Also returns how many reports this copy holds.")
    Ping ping() {
        return snapshot();
    }

    @PutMapping("/admin/delay")
    @Operation(summary = "Change the simulated distance",
            description = "Sets the delay added to every /api response of this region, e.g. to simulate the user moving away.")
    Ping setDelay(@Parameter(description = "Delay in milliseconds (0-5000)")
                  @RequestParam @Min(0) @Max(RegionSettings.MAX_DELAY_MS) int ms) {
        settings.setDelayMs(ms);
        return snapshot();
    }

    private Ping snapshot() {
        return new Ping(settings.region(), settings.delayMs(), reports.count(), replay.snapshot().eventsApplied());
    }
}
