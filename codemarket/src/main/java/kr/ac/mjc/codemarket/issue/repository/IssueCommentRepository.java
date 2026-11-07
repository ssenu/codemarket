package kr.ac.mjc.codemarket.issue.repository;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IssueCommentRepository extends JpaRepository<IssueComment, Long> {

    List<IssueComment> findByIssueIdOrderByIdAsc(Long issueId);
}
