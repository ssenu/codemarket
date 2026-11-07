package kr.ac.mjc.codemarket.ai.repository;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiEstimateRepository extends JpaRepository<AiEstimate, Long> {

    /** 회원이 from(오늘 0시) 이후 저장한 견적 수. 하루 횟수 제한에 쓴다. */
    long countByUserIdAndCreatedAtGreaterThanEqual(Long userId, LocalDateTime from);

    /** 그 IP에서 비회원으로 from(오늘 0시) 이후 저장한 견적 수. 회원이 저장한 행은 세지 않는다. */
    long countByUserIsNullAndIpHashAndCreatedAtGreaterThanEqual(String ipHash, LocalDateTime from);
}
