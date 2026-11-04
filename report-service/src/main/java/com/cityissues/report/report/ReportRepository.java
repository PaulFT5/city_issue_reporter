package com.cityissues.report.report;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ReportRepository extends JpaRepository<Report, Long>, JpaSpecificationExecutor<Report> {

    boolean existsByMergedIntoId(Long mergedIntoId);

    /** How many proposals (pending or decided) mention this report. */
    @org.springframework.data.jpa.repository.Query(value = "SELECT count(*) FROM proposal_report WHERE report_id = :id", nativeQuery = true)
    long countProposalLinks(@org.springframework.data.repository.query.Param("id") long id);
}
