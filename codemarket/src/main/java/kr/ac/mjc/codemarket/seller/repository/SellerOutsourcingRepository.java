package kr.ac.mjc.codemarket.seller.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 판매자 본인의 외주(마일스톤, 계약, 채팅방)를 읽기만 하는 Repository. JpaRepository를 상속하지 않는다.
 * 모든 쿼리는 계약이나 채팅방의 판매자 id를 조건으로 넣는다.
 */
public interface SellerOutsourcingRepository extends Repository<Milestone, Long> {

    /** 정산 대상: 승인된 마일스톤. 수수료는 서비스가 Money.floor(amount, feeRate)로 계산한다. */
    @Query("""
            select m.approvedAt as settledAt, c.title as contractTitle, m.seq as seq, m.title as milestoneTitle,
                   cl.nickname as clientName, m.amount as amount, c.feeRate as feeRate
            from Milestone m join m.contract c join c.client cl
            where c.seller.id = :sellerId and m.status = :status and m.approvedAt is not null
            order by m.approvedAt, m.id
            """)
    List<ApprovedMilestone> findApproved(@Param("sellerId") long sellerId, @Param("status") MilestoneStatus status);

    /** 승인 시각 기준 월별 마일스톤 금액 합계. */
    @Query("""
            select year(m.approvedAt) as yr, month(m.approvedAt) as mon, sum(m.amount) as total
            from Milestone m
            where m.contract.seller.id = :sellerId and m.status = :status and m.approvedAt >= :from
            group by year(m.approvedAt), month(m.approvedAt)
            """)
    List<MonthTotal> monthlyApproved(@Param("sellerId") long sellerId, @Param("status") MilestoneStatus status,
            @Param("from") LocalDateTime from);

    @Query("select count(c) from Contract c where c.seller.id = :sellerId and c.status = :status")
    long countContracts(@Param("sellerId") long sellerId, @Param("status") ContractStatus status);

    /** 진행 중 계약에 속한 마일스톤의 상태별 개수. 납품 대기, 승인 대기를 센다. */
    @Query("""
            select m.status as status, count(m) as total
            from Milestone m
            where m.contract.seller.id = :sellerId and m.contract.status = :contractStatus
            group by m.status
            """)
    List<StatusCount> countMilestonesByStatus(@Param("sellerId") long sellerId,
            @Param("contractStatus") ContractStatus contractStatus);

    /** 받은 외주 요청: 내가 판매자인 채팅방 중 요청이 아직 모집 중인 것. */
    @Query("""
            select r.id as roomId, q.title as title, cl.nickname as clientName, ts.id as targetSellerId,
                   q.budgetMin as budgetMin, q.budgetMax as budgetMax, q.dueDate as dueDate, q.createdAt as requestedAt
            from ChatRoom r join r.request q join r.client cl left join q.targetSeller ts
            where r.seller.id = :sellerId and q.status = :status
            order by q.createdAt desc, r.id desc
            """)
    List<ReceivedRequest> findOpenRequests(@Param("sellerId") long sellerId, @Param("status") RequestStatus status,
            Pageable pageable);

    /** 진행 중 계약과 마일스톤 진행도(승인 수 / 전체 수). */
    @Query("""
            select c.id as id, c.title as title, cl.nickname as clientName,
                   (select count(m) from Milestone m where m.contract = c) as milestoneCount,
                   (select count(m2) from Milestone m2 where m2.contract = c and m2.status = :approved) as approvedCount
            from Contract c join c.client cl
            where c.seller.id = :sellerId and c.status = :status
            order by c.paidAt desc, c.id desc
            """)
    List<ActiveContract> findContracts(@Param("sellerId") long sellerId, @Param("status") ContractStatus status,
            @Param("approved") MilestoneStatus approved, Pageable pageable);

    interface ApprovedMilestone {

        LocalDateTime getSettledAt();

        String getContractTitle();

        Integer getSeq();

        String getMilestoneTitle();

        String getClientName();

        Long getAmount();

        BigDecimal getFeeRate();
    }

    interface StatusCount {

        MilestoneStatus getStatus();

        Long getTotal();
    }

    interface ReceivedRequest {

        Long getRoomId();

        String getTitle();

        String getClientName();

        Long getTargetSellerId();

        Long getBudgetMin();

        Long getBudgetMax();

        LocalDate getDueDate();

        LocalDateTime getRequestedAt();
    }

    interface ActiveContract {

        Long getId();

        String getTitle();

        String getClientName();

        Long getMilestoneCount();

        Long getApprovedCount();
    }
}
