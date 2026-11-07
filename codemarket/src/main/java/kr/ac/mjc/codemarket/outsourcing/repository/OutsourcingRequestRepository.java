package kr.ac.mjc.codemarket.outsourcing.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutsourcingRequestRepository extends JpaRepository<OutsourcingRequest, Long> {

    List<OutsourcingRequest> findByClientIdAndStatus(Long clientId, RequestStatus status);

    /** 탈퇴하는 판매자를 지정한 요청. 탈퇴한 판매자는 요청을 받을 수 없으므로 열린 것은 마감한다(스펙 6.4). */
    List<OutsourcingRequest> findByTargetSellerIdAndStatus(Long targetSellerId, RequestStatus status);

    /** 요청 행을 잠근다. 같은 요청의 제안 고르기와 마감이 줄을 서서 방이 둘 생기거나 상태를 덮어쓰지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<OutsourcingRequest> findWithLockById(Long id);

    /**
     * 외주 게시판(O02): 공개 요청만. openOnly면 모집 중(OPEN)만, platforms 중 하나, 예산이 minBudget~maxBudget(null이면 제한 없음).
     * 예산은 최대 예산으로 보고, 최소만 적었으면("₩X 이상") 그 최소로 본다. 둘 다 없는 "협의"는 범위에 들지 않는다.
     * 정렬은 pageable로 받는다(BoardQuery.SortOption). 예산 정렬식은 이 쿼리의 별칭 r을 쓰므로 별칭을 바꾸지 않는다.
     */
    @Query(value = """
            select r from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or coalesce(r.budgetMax, r.budgetMin) >= :minBudget)
              and (:maxBudget is null or coalesce(r.budgetMax, r.budgetMin) <= :maxBudget)
            """, countQuery = """
            select count(r) from OutsourcingRequest r
            where r.targetSeller is null
              and (:openOnly = false or r.status = kr.ac.mjc.codemarket.outsourcing.model.RequestStatus.OPEN)
              and r.platform in :platforms
              and (:minBudget is null or coalesce(r.budgetMax, r.budgetMin) >= :minBudget)
              and (:maxBudget is null or coalesce(r.budgetMax, r.budgetMin) <= :maxBudget)
            """)
    Page<OutsourcingRequest> searchBoard(@Param("openOnly") boolean openOnly, @Param("platforms") Collection<Platform> platforms,
            @Param("minBudget") Long minBudget, @Param("maxBudget") Long maxBudget, Pageable pageable);

    /** 게시판 위의 "모집 중 N건". */
    long countByTargetSellerIsNullAndStatus(RequestStatus status);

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
