package com.cityissues.report.proposal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;

import java.util.List;

interface ProposalRepository extends JpaRepository<Proposal, Long> {

    List<Proposal> findByStatusOrderById(Proposal.Status status);

    List<Proposal> findAllByOrderById();

    /** Pending proposals of this kind that already mention one of the reports. */
    @Query("select distinct p from Proposal p join p.reportIds r "
            + "where p.status = com.cityissues.report.proposal.Proposal.Status.PENDING and p.kind = :kind and r in :ids")
    List<Proposal> findPendingContaining(@Param("kind") Proposal.Kind kind, @Param("ids") Collection<Long> ids);
}
