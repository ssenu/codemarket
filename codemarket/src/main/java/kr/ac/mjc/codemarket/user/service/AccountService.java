package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.JoinRequest;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final UserRepository users;
    private final EmailTokenService emailTokens;
    private final SessionTerminator sessions;
    private final PasswordEncoder encoder;
    private final AppProperties properties;
    private final Clock clock;

    public AccountService(UserRepository users, EmailTokenService emailTokens, SessionTerminator sessions,
            PasswordEncoder encoder, AppProperties properties, Clock clock) {
        this.users = users;
        this.emailTokens = emailTokens;
        this.sessions = sessions;
        this.encoder = encoder;
        this.properties = properties;
        this.clock = clock;
    }

    /** verifiedEmail은 세션에 저장된 인증 완료 이메일이다. 인증을 쓰지 않거나 없으면 null이다. */
    @Transactional
    public void join(JoinRequest request, String verifiedEmail) {
        String email = User.normalizeEmail(request.email());
        boolean verified = email.equals(verifiedEmail);
        if (properties.auth().emailVerificationRequired() && !verified) {
            throw BusinessException.forbidden("이메일 인증을 먼저 완료해 주세요.");
        }
        PasswordPolicy.validate(request.password());
        if (users.existsByEmail(email)) {
            throw BusinessException.conflict("이미 가입된 이메일입니다.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        users.save(User.register(email, encoder.encode(request.password()), request.nickname(), now,
                request.marketingAgreed(), verified ? now : null));
    }

    @Transactional
    public void resetPassword(String token, String newPassword) {
        PasswordPolicy.validate(newPassword);
        String email = emailTokens.consumePasswordReset(token);
        User user = users.findByEmail(email)
                .orElseThrow(() -> BusinessException.badRequest("링크가 만료되었거나 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요."));
        user.changePassword(encoder.encode(newPassword));
        // 메일로 받은 토큰을 썼으니 이메일 소유가 확인됐다. 이후 같은 이메일의 구글 로그인이 이 계정에 연결될 수 있다.
        user.markEmailVerified(LocalDateTime.now(clock));
        sessions.expireSessions(user.getId(), null);
    }

    /** 현재 세션은 유지하고 다른 기기의 세션을 끊는다. 남아 있는 재설정 링크도 무효로 한다. */
    @Transactional
    public void changePassword(long userId, String currentPassword, String newPassword, String currentSessionId) {
        User user = users.findById(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        if (!user.hasPassword()) {
            // 로그인 세션만으로 비밀번호를 만들게 하면, 세션을 빼앗긴 경우 계정을 넘겨주게 된다. 메일 확인을 거치게 한다.
            throw BusinessException.badRequest("비밀번호가 없는 계정입니다. 로그아웃한 뒤 비밀번호 찾기로 비밀번호를 만들어 주세요.");
        }
        if (!encoder.matches(currentPassword, user.getPasswordHash())) {
            throw BusinessException.badRequest("현재 비밀번호가 올바르지 않습니다.");
        }
        PasswordPolicy.validate(newPassword);
        user.changePassword(encoder.encode(newPassword));
        emailTokens.revokePasswordResets(user.getEmail());
        sessions.expireSessions(userId, currentSessionId);
    }
}
