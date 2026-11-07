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

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    long countByProductIdAndStatusIn(Long productId, Collection<IssueStatus> statuses);

    /** M03 목록. 비공개 이슈도 함께 읽고, 볼 수 없는 사람에게는 화면에서 제목을 가린다. */
    Page<Issue> findByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types,
            Pageable pageable);

    long countByProductIdAndStatusInAndTypeIn(Long productId, Collection<IssueStatus> statuses, Collection<IssueType> types);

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
     * avgResolveSeconds: resolvedSince 뒤에 해결된 이슈의 등록부터 해결까지 평균 초. 비공개 이슈도 센다.
     */
    @Query("""
            select sum(case when i.firstSellerReplyAt is not null and (i.firstSellerReplyAt - i.createdAt) by second <= :windowSeconds
                            then 1 else 0 end) as answered,
                   sum(case when i.firstSellerReplyAt is not null or i.createdAt <= :answerableBefore then 1 else 0 end) as eligible,
                   sum(case when i.status in :openStatuses then 1 else 0 end) as openCount,
                   avg(case when i.status = kr.ac.mjc.codemarket.issue.model.IssueStatus.RESOLVED and i.resolvedAt >= :resolvedSince
                            then (i.resolvedAt - i.createdAt) by second end) as avgResolveSeconds
            from Issue i where i.product.seller.id = :sellerId
            """)
    SellerIssueNumbers sellerNumbers(@Param("sellerId") long sellerId, @Param("windowSeconds") long windowSeconds,
            @Param("answerableBefore") LocalDateTime answerableBefore, @Param("resolvedSince") LocalDateTime resolvedSince,
            @Param("openStatuses") Collection<IssueStatus> openStatuses);
}
