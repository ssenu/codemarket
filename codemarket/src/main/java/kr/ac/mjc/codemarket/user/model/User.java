package kr.ac.mjc.codemarket.user.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "users")
public class User extends BaseEntity {

    public static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";
    private static final int MAX_LOGIN_FAILURES = 5;
    private static final int LOCK_MINUTES = 10;

    @Column(unique = true, columnDefinition = "varchar(255) character set utf8mb4 collate utf8mb4_bin")
    private String email;

    @Column(length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 30)
    private String nickname;

    @Column(length = 120)
    private String bio;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "avatar_file_id")
    private StoredFile avatarFile;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private Role role = Role.USER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private UserStatus status = UserStatus.ACTIVE;

    private LocalDateTime emailVerifiedAt;

    @Column(nullable = false)
    private LocalDateTime termsAgreedAt;

    @Column(nullable = false)
    private boolean marketingAgreed;

    @Column(nullable = false)
    private int failedLoginCount;

    private LocalDateTime lockedUntil;

    private LocalDateTime withdrawnAt;

    protected User() {
    }

    public static User register(String email, String passwordHash, String nickname, LocalDateTime termsAgreedAt,
            boolean marketingAgreed, LocalDateTime emailVerifiedAt) {
        User user = new User();
        user.email = normalizeEmail(email);
        user.passwordHash = passwordHash;
        user.nickname = nickname;
        user.termsAgreedAt = termsAgreedAt;
        user.marketingAgreed = marketingAgreed;
        user.emailVerifiedAt = emailVerifiedAt;
        return user;
    }

    /** 이메일은 항상 이 규칙으로 맞춘 뒤 저장하고 비교한다. 컬럼은 대소문자를 구분(utf8mb4_bin)한다. */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public void grantAdmin() {
        this.role = Role.ADMIN;
    }

    public void recordLoginFailure(LocalDateTime now) {
        failedLoginCount++;
        if (failedLoginCount >= MAX_LOGIN_FAILURES) {
            lockedUntil = now.plusMinutes(LOCK_MINUTES);
            failedLoginCount = 0;
        }
    }

    public void recordLoginSuccess() {
        failedLoginCount = 0;
        lockedUntil = null;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }

    public boolean isActive() {
        return status == UserStatus.ACTIVE;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        recordLoginSuccess();
    }

    public void updateProfile(String nickname, String bio) {
        this.nickname = nickname;
        this.bio = bio;
    }

    public void changeAvatar(StoredFile avatarFile) {
        this.avatarFile = avatarFile;
    }

    /** 행을 지우지 않고 개인정보만 지운다. 같은 이메일로 다시 가입할 수 있다. */
    public void withdraw(LocalDateTime now) {
        email = null;
        passwordHash = null;
        nickname = WITHDRAWN_NICKNAME;
        bio = null;
        avatarFile = null;
        marketingAgreed = false;
        status = UserStatus.WITHDRAWN;
        withdrawnAt = now;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getNickname() {
        return nickname;
    }

    public String getBio() {
        return bio;
    }

    public StoredFile getAvatarFile() {
        return avatarFile;
    }

    public Role getRole() {
        return role;
    }

    public UserStatus getStatus() {
        return status;
    }

    public LocalDateTime getEmailVerifiedAt() {
        return emailVerifiedAt;
    }

    public LocalDateTime getWithdrawnAt() {
        return withdrawnAt;
    }
}
