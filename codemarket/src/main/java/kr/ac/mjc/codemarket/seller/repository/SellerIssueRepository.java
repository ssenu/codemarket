package kr.ac.mjc.codemarket.seller.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 판매자 본인 상품에 달린 이슈를 읽기만 하는 Repository. JpaRepository를 상속하지 않는다.
 * "미응답"은 판매자의 첫 댓글(firstSellerReplyAt)이 없는 열린 이슈다. 상태만 바꾼 이슈도 미응답으로 센다.
 */
public interface SellerIssueRepository extends Repository<Issue, Long> {

    @Query("""
            select count(i) as total, coalesce(sum(case when i.createdAt < :overdueBefore then 1 else 0 end), 0) as overdue
            from Issue i
            where i.product.seller.id = :sellerId and i.firstSellerReplyAt is null and i.status in :statuses
            """)
    UnansweredCount countUnanswered(@Param("sellerId") long sellerId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("overdueBefore") LocalDateTime overdueBefore);

    /** 오래된 이슈가 먼저 온다. 72시간 응답률에 먼저 걸리는 것부터 답하게 한다. */
    @Query("""
            select i.id as id, i.title as title, i.type as type, i.privateIssue as privateIssue, i.createdAt as createdAt,
                   p.id as productId, p.title as productTitle
            from Issue i join i.product p
            where p.seller.id = :sellerId and i.firstSellerReplyAt is null and i.status in :statuses
            order by i.createdAt, i.id
            """)
    List<UnansweredIssue> findUnanswered(@Param("sellerId") long sellerId, @Param("statuses") Collection<IssueStatus> statuses,
            Pageable pageable);

    interface UnansweredCount {

        Number getTotal();

        Number getOverdue();
    }

    interface UnansweredIssue {

        Long getId();

        String getTitle();

        IssueType getType();

        Boolean getPrivateIssue();

        LocalDateTime getCreatedAt();

        Long getProductId();

        String getProductTitle();
    }
}
