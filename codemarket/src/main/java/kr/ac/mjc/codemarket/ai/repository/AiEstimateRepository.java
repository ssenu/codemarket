package kr.ac.mjc.codemarket.ai.repository;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiEstimateRepository extends JpaRepository<AiEstimate, Long> {

    long countByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);

    long countByUserIsNullAndIpHashAndCreatedAtAfter(String ipHash, LocalDateTime after);
}
