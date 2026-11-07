package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "email_token", indexes = {
        @Index(columnList = "email, purpose, createdAt"),
        @Index(columnList = "requestIpHash, createdAt"),
        @Index(columnList = "tokenHash")
})
public class EmailToken extends BaseEntity {

    private static final int MAX_ATTEMPTS = 5;

    @Column(nullable = false, columnDefinition = "varchar(255) character set utf8mb4 collate utf8mb4_bin")
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private EmailTokenPurpose purpose;

    @Column(nullable = false, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private int attemptCount;

    @Column(nullable = false, length = 64)
    private String requestIpHash;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    private LocalDateTime verifiedAt;

    private LocalDateTime usedAt;

    protected EmailToken() {
    }

    public EmailToken(String email, EmailTokenPurpose purpose, String tokenHash, String requestIpHash, LocalDateTime expiresAt) {
        this.email = email;
        this.purpose = purpose;
        this.tokenHash = tokenHash;
        this.requestIpHash = requestIpHash;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(LocalDateTime now) {
        return usedAt == null && attemptCount < MAX_ATTEMPTS && expiresAt.isAfter(now);
    }

    public void recordFailedAttempt() {
        attemptCount++;
    }

    public void markVerified(LocalDateTime now) {
        verifiedAt = now;
        usedAt = now;
    }

    public void markUsed(LocalDateTime now) {
        usedAt = now;
    }

    public String getEmail() {
        return email;
    }

    public String getTokenHash() {
        return tokenHash;
    }
}
