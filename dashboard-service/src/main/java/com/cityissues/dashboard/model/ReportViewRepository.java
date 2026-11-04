package com.cityissues.dashboard.model;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface ReportViewRepository extends JpaRepository<ReportView, Long>, JpaSpecificationExecutor<ReportView> {

    /** Cheap pre-filter for the nearby search: a lat/lon box around the point. */
    List<ReportView> findByLatBetweenAndLonBetween(double minLat, double maxLat, double minLon, double maxLon);
}
