package com.cityissues.report.proposal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

interface ProposalRepository extends JpaRepository<Proposal, Long> {

    List<Proposal> findByStatusOrderById(Proposal.Status status);

    List<Proposal> findAllByOrderById();
}
