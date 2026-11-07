package kr.ac.mjc.codemarket.issue.repository;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.Issue;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    List<Issue> findByProductIdOrderByIdDesc(Long productId);
}
