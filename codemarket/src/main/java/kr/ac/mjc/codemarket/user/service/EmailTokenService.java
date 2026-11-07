package kr.ac.mjc.codemarket.user.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.mail.MailRequested;
import kr.ac.mjc.codemarket.common.security.Hashes;
import kr.ac.mjc.codemarket.user.model.EmailToken;
import kr.ac.mjc.codemarket.user.model.EmailTokenPurpose;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.EmailTokenRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailTokenService {

    private static final int CODE_MINUTES = 10;
    private static final int RESET_MINUTES = 30;
    private static final int RESEND_SECONDS = 60;
    private static final int MAX_PER_EMAIL_HOUR = 5;
    private static final int MAX_PER_IP_HOUR = 20;

    private final EmailTokenRepository tokens;
    private final UserRepository users;
    private final AuthMails mails;
    private final ApplicationEventPublisher events;
    private final AppProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public EmailTokenService(EmailTokenRepository tokens, UserRepository users, AuthMails mails,
            ApplicationEventPublisher events, AppProperties properties, Clock clock) {
        this.tokens = tokens;
        this.users = users;
        this.mails = mails;
        this.events = events;
        this.properties = properties;
        this.clock = clock;
    }

    /** 가입 여부와 관계없이 같은 응답과 같은 기록을 남기고, 메일 내용만 다르다. */
    @Transactional
    public void issueSignupCode(String email, String ip) {
        LocalDateTime now = LocalDateTime.now(clock);
        String ipHash = ipHash(ip);
        checkLimits(email, ipHash, now);

        String code = "%06d".formatted(random.nextInt(1_000_000));
        EmailToken token = tokens.save(new EmailToken(email, EmailTokenPurpose.SIGNUP, Hashes.sha256Hex(code), ipHash, now.plusMinutes(CODE_MINUTES)));

        // 이미 가입된 주소면 요청 문자열이 아니라 저장된 주소로 알린다.
        Optional<User> registered = users.findByEmail(email);
        events.publishEvent(new MailRequested(registered.isPresent()
                ? mails.alreadyRegistered(registered.get().getEmail(), token.getId())
                : mails.signupCode(email, code, token.getId())));
    }

    /** 틀린 횟수는 저장해야 하므로 실패해도 트랜잭션을 되돌리지 않는다. */
    @Transactional(noRollbackFor = BusinessException.class)
    public void verifySignupCode(String email, String code) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailToken token = tokens.findFirstByEmailAndPurposeOrderByIdDesc(email, EmailTokenPurpose.SIGNUP)
                .filter(found -> found.isUsable(now))
                .orElseThrow(EmailTokenService::invalidCode);
        if (!Hashes.sameHash(token.getTokenHash(), Hashes.sha256Hex(code))) {
            token.recordFailedAttempt();
            throw invalidCode();
        }
        token.markVerified(now);
    }

    @Transactional
    public void issuePasswordReset(String email, String ip) {
        LocalDateTime now = LocalDateTime.now(clock);
        String ipHash = ipHash(ip);
        checkLimits(email, ipHash, now);

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        EmailToken token = tokens.save(new EmailToken(email, EmailTokenPurpose.PASSWORD_RESET, Hashes.sha256Hex(rawToken), ipHash, now.plusMinutes(RESET_MINUTES)));

        // 메일은 요청 문자열이 아니라 저장된 주소로 보낸다.
        users.findByEmail(email)
                .ifPresent(user -> events.publishEvent(new MailRequested(mails.passwordReset(user.getEmail(), rawToken, token.getId()))));
    }

    /** 유효한 토큰이면 사용 처리하고 이메일을 돌려준다. */
    @Transactional
    public String consumePasswordReset(String rawToken) {
        LocalDateTime now = LocalDateTime.now(clock);
        EmailToken token = tokens.findByTokenHashAndPurpose(Hashes.sha256Hex(rawToken), EmailTokenPurpose.PASSWORD_RESET)
                .filter(found -> found.isUsable(now))
                .orElseThrow(() -> BusinessException.badRequest("링크가 만료되었거나 올바르지 않습니다. 비밀번호 찾기를 다시 진행해 주세요."));
        String email = token.getEmail();
        token.markUsed(now);
        revokePasswordResets(email);
        return email;
    }

    /** 그 주소의 아직 쓰지 않은 재설정 링크를 모두 못 쓰게 한다. 비밀번호를 바꿀 때 부른다. */
    @Transactional
    public void revokePasswordResets(String email) {
        tokens.markAllUsed(email, EmailTokenPurpose.PASSWORD_RESET, LocalDateTime.now(clock));
    }

    private void checkLimits(String email, String ipHash, LocalDateTime now) {
        if (tokens.countByEmailAndCreatedAtAfter(email, now.minusSeconds(RESEND_SECONDS)) > 0) {
            throw BusinessException.tooManyRequests("메일은 60초에 한 번만 보낼 수 있습니다. 잠시 후 다시 시도해 주세요.");
        }
        if (tokens.countByEmailAndCreatedAtAfter(email, now.minusHours(1)) >= MAX_PER_EMAIL_HOUR
                || tokens.countByRequestIpHashAndCreatedAtAfter(ipHash, now.minusHours(1)) >= MAX_PER_IP_HOUR) {
            throw BusinessException.tooManyRequests("요청이 너무 많습니다. 1시간 뒤에 다시 시도해 주세요.");
        }
    }

    private String ipHash(String ip) {
        return Hashes.sha256Hex(properties.security().hashSalt() + ip);
    }

    private static BusinessException invalidCode() {
        return BusinessException.badRequest("인증 코드가 올바르지 않거나 만료되었습니다.");
    }
}
