package com.cityissues.report.seed;

import com.cityissues.events.IssueType;
import com.cityissues.report.report.ReportService;
import com.cityissues.report.web.Errors;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static com.cityissues.events.IssueType.LIGHTING;
import static com.cityissues.events.IssueType.OTHER;
import static com.cityissues.events.IssueType.PEDESTRIAN_HAZARD;
import static com.cityissues.events.IssueType.ROAD_HAZARD;
import static com.cityissues.events.IssueType.WASTE_CLEANLINESS;

/** Demo data: 30 reports in Timișoara spread over yesterday, including 5 deliberate duplicate clusters. */
@RestController
@RequestMapping("/api/seed")
@Tag(name = "Seed", description = "Demo data")
class SeedController {

    private record Seed(IssueType type, double lat, double lon, String description) {
    }

    private static final List<Seed> SEEDS = List.of(
            // Cluster 1: pothole at Piața Victoriei (3 reports)
            new Seed(ROAD_HAZARD, 45.75372, 21.22571, "Deep pothole in front of the Opera, cars swerve around it"),
            new Seed(ROAD_HAZARD, 45.75385, 21.22590, "Big hole in the road near the Opera House, almost damaged my tyre"),
            new Seed(ROAD_HAZARD, 45.75360, 21.22555, "Pothole on Piața Victoriei, filled with water after the rain"),
            // Cluster 2: street lights out on Bd. Vasile Pârvan (2)
            new Seed(LIGHTING, 45.74730, 21.22640, "Three street lights are off along Vasile Pârvan near the university"),
            new Seed(LIGHTING, 45.74755, 21.22610, "Dark stretch of boulevard by the UPT rectorate, lamps not working"),
            // Cluster 3: overflowing bins in Complexul Studențesc (3)
            new Seed(WASTE_CLEANLINESS, 45.74700, 21.23900, "Bins overflowing next to the student dorms, rubbish on the pavement"),
            new Seed(WASTE_CLEANLINESS, 45.74712, 21.23925, "Garbage containers full for days at Complexul Studențesc"),
            new Seed(WASTE_CLEANLINESS, 45.74690, 21.23880, "Overflowing recycling bins near dorm C12, it smells"),
            // Cluster 4: pothole on Calea Aradului (2)
            new Seed(ROAD_HAZARD, 45.77900, 21.21900, "Pothole in the right lane of Calea Aradului before the tram stop"),
            new Seed(ROAD_HAZARD, 45.77915, 21.21885, "Damaged asphalt on Calea Aradului, a big crack and a hole"),
            // Cluster 5: broken sidewalk at Piața Unirii (2)
            new Seed(PEDESTRIAN_HAZARD, 45.75780, 21.22910, "Loose paving stones in Piața Unirii, someone tripped"),
            new Seed(PEDESTRIAN_HAZARD, 45.75792, 21.22935, "Broken pavement tiles near the Dome, dangerous for the elderly"),
            // Near cluster 1 but a different type: must NOT be merged with the potholes
            new Seed(LIGHTING, 45.75378, 21.22580, "Decorative lamp in front of the Opera is flickering"),
            // Singles
            new Seed(ROAD_HAZARD, 45.72400, 21.20100, "Missing manhole cover on Calea Șagului near Shopping City"),
            new Seed(ROAD_HAZARD, 45.76000, 21.24700, "Tram rails sticking out of the asphalt at Piața Traian"),
            new Seed(ROAD_HAZARD, 45.73400, 21.24800, "Road surface sinking on Calea Buziașului"),
            new Seed(ROAD_HAZARD, 45.76800, 21.18800, "Gravel and potholes on a side street in Ronaț"),
            new Seed(PEDESTRIAN_HAZARD, 45.75050, 21.20800, "Pedestrian crossing paint faded near Gara de Nord"),
            new Seed(PEDESTRIAN_HAZARD, 45.77200, 21.23900, "Fallen tree branch blocking the sidewalk on Calea Lipovei"),
            new Seed(PEDESTRIAN_HAZARD, 45.75200, 21.22100, "Broken bench with sharp edges in Parcul Central"),
            new Seed(LIGHTING, 45.76600, 21.22750, "Underpass lights off near Iulius Town"),
            new Seed(LIGHTING, 45.74000, 21.19800, "Whole street dark in Dâmbovița since last week"),
            new Seed(LIGHTING, 45.75900, 21.22100, "Traffic-island lamp knocked over near Piața 700"),
            new Seed(WASTE_CLEANLINESS, 45.76100, 21.19500, "Illegal dumping of construction waste in Mehala"),
            new Seed(WASTE_CLEANLINESS, 45.75100, 21.22900, "Litter all over the lawn in Parcul Rozelor after the weekend"),
            new Seed(WASTE_CLEANLINESS, 45.75690, 21.23350, "Bins not emptied behind the Bastion"),
            new Seed(WASTE_CLEANLINESS, 45.77300, 21.24000, "Overflowing bins at the Calea Lipovei market"),
            new Seed(OTHER, 45.75500, 21.23000, "Graffiti on the wall of a historic building on Strada Mercy"),
            new Seed(OTHER, 45.74500, 21.21500, "Water leaking from a broken hydrant on Bd. Eroilor"),
            new Seed(OTHER, 45.76300, 21.21000, "Stray dogs gathering near the school playground"));

    private final ReportService reports;

    SeedController(ReportService reports) {
        this.reports = reports;
    }

    /** Bundled demo photos: seed-photos/{TYPE}-{1..3}.jpg (Wikimedia Commons, see seed-photos/CREDITS.md). */
    private static final int PHOTOS_PER_TYPE = 3;
    private final Random random = new Random();

    private byte[] randomPhoto(IssueType type) {
        int n = 1 + random.nextInt(PHOTOS_PER_TYPE);
        try (InputStream in = new ClassPathResource("seed-photos/" + type + "-" + n + ".jpg").getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Missing seed photo for " + type, e);
        }
    }

    @PostMapping
    @Operation(summary = "Load demo reports",
            description = "Only works on an empty database (409 otherwise). Each report gets a random demo photo of its type.")
    Map<String, Integer> seed() {
        if (reports.count() > 0) {
            throw Errors.conflict("The database already has reports");
        }
        Instant yesterday = LocalDate.now(ZoneId.of("Europe/Bucharest")).minusDays(1)
                .atTime(7, 0).atZone(ZoneId.of("Europe/Bucharest")).toInstant();
        for (int i = 0; i < SEEDS.size(); i++) {
            Seed s = SEEDS.get(i);
            reports.createSeed(s.type(), s.description(), s.lat(), s.lon(), randomPhoto(s.type()),
                    yesterday.plus(Duration.ofMinutes(25L * i)));
        }
        return Map.of("created", SEEDS.size());
    }
}
