package com.cityissues.dashboard.query;

import com.cityissues.dashboard.model.ReportDto;
import com.cityissues.dashboard.model.ReportView;
import com.cityissues.dashboard.model.ReportViewRepository;
import com.cityissues.events.Crew;
import com.cityissues.events.IssueType;
import com.cityissues.events.ReportStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
class QueryService {

    static final ZoneId CITY_ZONE = ZoneId.of("Europe/Bucharest");
    private static final double EARTH_RADIUS_M = 6_371_000;
    private static final double METRES_PER_DEGREE_LAT = 111_320;

    record NearbyReport(ReportDto report, long distanceM) {
    }

    record CrewLoad(Crew crew, long assigned, long priority1, long priority2, long priority3, long waitingNew) {
    }

    record Stats(long total, Map<ReportStatus, Long> byStatus, Map<IssueType, Long> byType,
                 long createdToday, long createdYesterday) {
    }

    private final ReportViewRepository reports;

    QueryService(ReportViewRepository reports) {
        this.reports = reports;
    }

    List<ReportDto> list(ReportStatus status, IssueType type, Instant since) {
        Specification<ReportView> filter = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (status != null) where.add(cb.equal(root.get("status"), status));
            if (type != null) where.add(cb.equal(root.get("issueType"), type));
            if (since != null) where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), since));
            return cb.and(where.toArray(Predicate[]::new));
        };
        return reports.findAll(filter, Sort.by("id")).stream().map(ReportDto::of).toList();
    }

    ReportDto get(long id) {
        return ReportDto.of(find(id));
    }

    /** Box pre-filter in the DB, then exact Haversine distance; nearest first. The report itself is excluded. */
    List<NearbyReport> nearby(long id, int radiusM, boolean sameType, boolean openOnly) {
        ReportView origin = find(id);
        double dLat = radiusM / METRES_PER_DEGREE_LAT;
        double dLon = radiusM / (METRES_PER_DEGREE_LAT * Math.cos(Math.toRadians(origin.getLat())));
        return reports.findByLatBetweenAndLonBetween(origin.getLat() - dLat, origin.getLat() + dLat,
                        origin.getLon() - dLon, origin.getLon() + dLon).stream()
                .filter(r -> !r.getId().equals(origin.getId()))
                .filter(r -> !sameType || r.getIssueType() == origin.getIssueType())
                .filter(r -> !openOnly || r.isOpen())
                .map(r -> new NearbyReport(ReportDto.of(r), Math.round(haversineM(origin, r))))
                .filter(n -> n.distanceM() <= radiusM)
                .sorted(Comparator.comparingLong(NearbyReport::distanceM))
                .toList();
    }

    /** Per crew: assigned reports (total and per priority) and NEW reports whose type normally goes to it. */
    List<CrewLoad> crewLoad() {
        List<ReportView> open = reports.findAll().stream().filter(ReportView::isOpen).toList();
        return Arrays.stream(Crew.values()).map(crew -> {
            List<ReportView> assigned = open.stream()
                    .filter(r -> r.getStatus() == ReportStatus.ASSIGNED && r.getCrew() == crew).toList();
            long waiting = open.stream()
                    .filter(r -> r.getStatus() == ReportStatus.NEW && r.getIssueType().defaultCrew() == crew).count();
            return new CrewLoad(crew, assigned.size(), countPriority(assigned, 1), countPriority(assigned, 2),
                    countPriority(assigned, 3), waiting);
        }).toList();
    }

    Stats stats() {
        List<ReportView> all = reports.findAll();
        Map<ReportStatus, Long> byStatus = new EnumMap<>(ReportStatus.class);
        for (ReportStatus s : ReportStatus.values()) byStatus.put(s, 0L);
        Map<IssueType, Long> byType = new EnumMap<>(IssueType.class);
        for (IssueType t : IssueType.values()) byType.put(t, 0L);
        LocalDate today = LocalDate.now(CITY_ZONE);
        long createdToday = 0, createdYesterday = 0;
        for (ReportView r : all) {
            byStatus.merge(r.getStatus(), 1L, Long::sum);
            byType.merge(r.getIssueType(), 1L, Long::sum);
            LocalDate day = r.getCreatedAt().atZone(CITY_ZONE).toLocalDate();
            if (day.equals(today)) createdToday++;
            else if (day.equals(today.minusDays(1))) createdYesterday++;
        }
        return new Stats(all.size(), byStatus, byType, createdToday, createdYesterday);
    }

    private ReportView find(long id) {
        return reports.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Report " + id + " not found"));
    }

    private static long countPriority(List<ReportView> reports, int priority) {
        return reports.stream().filter(r -> r.getPriority() != null && r.getPriority() == priority).count();
    }

    static double haversineM(ReportView a, ReportView b) {
        double dLat = Math.toRadians(b.getLat() - a.getLat());
        double dLon = Math.toRadians(b.getLon() - a.getLon());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a.getLat())) * Math.cos(Math.toRadians(b.getLat()))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
    }
}
