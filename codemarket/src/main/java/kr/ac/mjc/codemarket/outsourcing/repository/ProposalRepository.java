package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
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

    boolean existsByRequestIdAndSellerId(Long requestId, Long sellerId);

    Optional<Proposal> findByRequestIdAndSellerId(Long requestId, Long sellerId);

    /** 제안의 요청 id만 읽는다. 요청 행을 잠근 뒤에 제안을 읽기 위해서다. */
    @Query("select p.request.id from Proposal p where p.id = :id")
    Optional<Long> findRequestIdById(@Param("id") Long id);

    /** 게시판과 내 외주의 "제안 N": 여러 요청의 제안 수를 한 번에 센다. 제안이 없는 요청은 결과에 없다. */
    @Query("select p.request.id as requestId, count(p) as proposals from Proposal p where p.request.id in :requestIds group by p.request.id")
    List<RequestProposals> countByRequestIds(@Param("requestIds") Collection<Long> requestIds);

    /** 내 정보(U01)의 내 외주: 내가 보낸 제안 50개를 새것부터. */
    List<Proposal> findTop50BySellerIdOrderByIdDesc(Long sellerId);
}
