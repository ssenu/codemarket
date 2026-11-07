package kr.ac.mjc.codemarket.issue.repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.issue.model.Issue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    List<Issue> findByProductIdOrderByIdDesc(Long productId);

    /**
     * 행 잠금으로 같은 이슈의 댓글, 상태 변경, 재오픈, 공개 전환을 한 줄로 세운다. Hibernate는 바뀐 엔티티의 모든 컬럼을
     * UPDATE하므로, 잠그지 않으면 동시에 끝난 두 요청 중 나중 것이 앞 요청의 상태나 첫 답변 시각을 옛 값으로 덮어쓴다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Issue> findWithLockById(Long id);
}
