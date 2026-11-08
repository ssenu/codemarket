package kr.ac.mjc.codemarket.issue.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    /** 판매자 한 명의 이슈 수치. 이슈가 하나도 없으면 합계와 평균이 null이다. */
    interface SellerIssueNumbers {
        Number getAnswered();

        Number getEligible();

        Number getOpenCount();

        Number getAvgResolveSeconds();
    }

    /** 여러 판매자의 응답률 재료(sellerNumbers의 answered, eligible과 같은 정의). */
    interface SellerResponseNumbers {
        Long getSellerId();

        Number getAnswered();

        Number getEligible();
    }

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    /**
     * 상품의 열린 이슈 수. seeAll(판매자, 관리자)이 아니면 비공개 이슈는 viewerId가 쓴 것만 센다(비회원은 -1).
     */
    @Query("""
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    long countVisible(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId);

    /** M03 목록. 비공개 이슈는 seeAll이거나 viewerId가 쓴 것만 읽는다(비회원은 viewerId -1). */
    @Query(value = """
            select i from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """, countQuery = """
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    Page<Issue> findVisible(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("types") Collection<IssueType> types, @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId,
            Pageable pageable);

    /** 유형 필터를 건 개수. 보이는 범위 규칙은 findVisible과 같다. */
    @Query("""
            select count(i) from Issue i where i.product.id = :productId and i.status in :statuses and i.type in :types
              and (:seeAll = true or i.privateIssue = false or i.author.id = :viewerId)
            """)
    long countVisibleOfTypes(@Param("productId") long productId, @Param("statuses") Collection<IssueStatus> statuses,
            @Param("types") Collection<IssueType> types, @Param("seeAll") boolean seeAll, @Param("viewerId") long viewerId);

    /** 내 정보(U01)의 내 이슈: 내가 쓴 이슈를 최근 것부터 100개까지. */
    List<Issue> findTop100ByAuthorIdOrderByIdDesc(Long authorId);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);

    /**
     * 이슈 응답률(스펙 7.3)과 평균 해결 시간의 재료를 판매자의 모든 상품에서 한 번에 센다.
     * answered: 등록 후 windowSeconds 안에 판매자가 첫 댓글을 단 이슈. eligible: 판매자가 답했거나 answerableBefore 전에 등록된 이슈.
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다(openCount만 공개된 상품의 공개 이슈로 센다: O01이 공개 화면이라서).
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses and i.privateIssue = false
                                 and i.product.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);

    /** 홈의 제작자 카드: 판매자 여러 명의 응답률 재료를 한 번에 센다. 이슈가 없는 판매자는 결과에 없다. */
    @Query("""
            select i.product.seller.id as sellerId,
                   sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible
            from Issue i where i.product.seller.id in :sellerIds
            group by i.product.seller.id
            """)
    List<SellerResponseNumbers> sellerResponseNumbers(@Param("sellerIds") Collection<Long> sellerIds,
            @Param("windowSeconds") long windowSeconds, @Param("answerableBefore") LocalDateTime answerableBefore);
}
