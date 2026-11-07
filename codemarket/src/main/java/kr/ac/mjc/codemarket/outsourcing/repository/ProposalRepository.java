package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProposalRepository extends JpaRepository<Proposal, Long> {

    /** 요청별 제안 수. */
    interface RequestProposals {
        Long getRequestId();

        Number getProposals();
    }

    List<Proposal> findByRequestIdOrderByIdDesc(Long requestId);

    long countByRequestId(Long requestId);

    /** 게시판과 내 외주의 "제안 N": 여러 요청의 제안 수를 한 번에 센다. 제안이 없는 요청은 결과에 없다. */
    @Query("select p.request.id as requestId, count(p) as proposals from Proposal p where p.request.id in :requestIds group by p.request.id")
    List<RequestProposals> countByRequestIds(@Param("requestIds") Collection<Long> requestIds);

    /** 내 정보(U01)의 내 외주: 내가 보낸 제안 50개를 새것부터. */
    List<Proposal> findTop50BySellerIdOrderByIdDesc(Long sellerId);
}
