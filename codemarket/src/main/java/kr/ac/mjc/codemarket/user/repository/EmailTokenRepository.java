package kr.ac.mjc.codemarket.user.repository;

import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.EmailToken;
import kr.ac.mjc.codemarket.user.model.EmailTokenPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailTokenRepository extends JpaRepository<EmailToken, Long> {

    long countByEmailAndCreatedAtAfter(String email, LocalDateTime after);

    long countByRequestIpHashAndCreatedAtAfter(String requestIpHash, LocalDateTime after);

    Optional<EmailToken> findFirstByEmailAndPurposeOrderByIdDesc(String email, EmailTokenPurpose purpose);

    Optional<EmailToken> findByTokenHashAndPurpose(String tokenHash, EmailTokenPurpose purpose);
}
