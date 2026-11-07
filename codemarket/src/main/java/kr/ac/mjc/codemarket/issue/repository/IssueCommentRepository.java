package kr.ac.mjc.codemarket.issue.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IssueCommentRepository extends JpaRepository<IssueComment, Long> {

    interface IssueCommentCount {
        Long getIssueId();

        long getCount();
    }

    List<IssueComment> findByIssueIdOrderByIdAsc(Long issueId);

    /** 이슈마다 댓글 수. 상태 변경 기록은 세지 않는다. 목록 화면에서 한 번에 읽는다. */
    @Query("""
            select c.issue.id as issueId, count(c) as count from IssueComment c
            where c.issue.id in :issueIds and c.kind = kr.ac.mjc.codemarket.issue.model.IssueCommentKind.COMMENT
            group by c.issue.id
            """)
    List<IssueCommentCount> countCommentsByIssueIds(@Param("issueIds") Collection<Long> issueIds);
}
