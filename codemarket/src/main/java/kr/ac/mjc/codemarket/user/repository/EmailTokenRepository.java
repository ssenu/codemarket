package kr.ac.mjc.codemarket.user.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.EmailToken;
import kr.ac.mjc.codemarket.user.model.EmailTokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {

    long countByEmailAndCreatedAtAfter(String email, LocalDateTime after);

    long countByRequestIpHashAndCreatedAtAfter(String requestIpHash, LocalDateTime after);

    /** 행 잠금으로 시도 횟수 갱신과 사용 처리가 동시에 겹치지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailToken> findFirstByEmailAndPurposeOrderByIdDesc(String email, EmailTokenPurpose purpose);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailToken> findByTokenHashAndPurpose(String tokenHash, EmailTokenPurpose purpose);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update EmailToken t set t.usedAt = :now where t.email = :email and t.purpose = :purpose and t.usedAt is null")
    int markAllUsed(@Param("email") String email, @Param("purpose") EmailTokenPurpose purpose, @Param("now") LocalDateTime now);
}
