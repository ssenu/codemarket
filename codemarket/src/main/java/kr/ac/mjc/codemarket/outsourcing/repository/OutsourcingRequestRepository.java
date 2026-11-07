package kr.ac.mjc.codemarket.outsourcing.repository;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /** 내 정보(U01)의 내 외주: 내가 올린 요청 50개를 새것부터. */
    List<OutsourcingRequest> findTop50ByClientIdOrderByIdDesc(Long clientId);

    /**
     * 계약 결제가 끝나면 모집 중인 요청을 MATCHED로 바꾼다(스펙 7.5). 의뢰인이 이미 마감했으면 그대로 둔다(OutsourcingRequest.markMatched와 같은 규칙).
     * 마감과 동시에 일어나도 서로 덮어쓰지 않게 조건을 건 UPDATE 한 줄로 바꾼다.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update OutsourcingRequest r set r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.MATCHED, r.updatedAt = :now
            where r.id = :id and r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN
            """)
    int markMatched(@Param("id") Long id, @Param("now") LocalDateTime now);
}
