package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProposalRepository extends JpaRepository<Proposal, Long> {

    List<Proposal> findByRequestIdOrderByIdDesc(Long requestId);

    long countByRequestId(Long requestId);
}
