package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.user.dto.AuthRequests;
import kr.ac.mjc.codemarket.user.dto.AuthRequests.GoogleJoinRequest;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.GoogleLoginResult.Reason;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 구글 계정과 이 사이트 계정을 잇는 규칙.
 * 1) 연결된 구글 계정(sub)이면 그 계정. 2) 구글이 확인한 이메일과 같은 계정이 있고, 그 계정도 이메일 확인을 마쳤으면 연결한다.
 * 3) 확인된 이메일인데 계정이 없으면 닉네임을 정하러 간다. 확인되지 않은 이메일은 연결도 가입도 하지 않는다.
 * 이메일 확인을 마치지 않은 기존 계정에는 연결하지 않는다. 이메일 인증이 꺼져 있으면 남의 이메일로 먼저 가입해 둘 수 있어서,
 * 연결하면 그 사람이 정한 비밀번호와 세션이 진짜 주인의 계정에 남는다. 비밀번호 찾기로 이메일을 확인하면 연결된다.
 */
@Service
public class GoogleAccountService {

    private final UserRepository users;
    private final Clock clock;

    public GoogleAccountService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public GoogleLoginResult resolve(String sub, String email, boolean emailVerified) {
        Optional<User> linked = users.findByGoogleSub(sub);
        if (linked.isPresent()) {
            User user = linked.get();
            return user.isActive() ? new GoogleLoginResult.Login(user.getId()) : new GoogleLoginResult.Rejected(Reason.INACTIVE);
        }
        if (email == null || !email.strip().matches(AuthRequests.EMAIL_ASCII)) {
            return new GoogleLoginResult.Rejected(emailVerified ? Reason.INVALID_EMAIL : Reason.UNVERIFIED_NEW);
        }
        String normalized = User.normalizeEmail(email);
        Optional<User> sameEmail = users.findByEmail(normalized);
        if (!emailVerified) {
            return new GoogleLoginResult.Rejected(sameEmail.isPresent() ? Reason.UNVERIFIED_EXISTING : Reason.UNVERIFIED_NEW);
        }
        if (sameEmail.isEmpty()) {
            return new GoogleLoginResult.SignupRequired(sub, normalized);
        }
        User user = sameEmail.get();
        if (!user.isActive()) {
            return new GoogleLoginResult.Rejected(Reason.INACTIVE);
        }
        if (user.getGoogleSub() != null) {
            return new GoogleLoginResult.Rejected(Reason.OTHER_GOOGLE);
        }
        if (!user.isEmailVerified()) {
            return new GoogleLoginResult.Rejected(Reason.UNVERIFIED_LOCAL);
        }
        user.linkGoogle(sub, LocalDateTime.now(clock));
        return new GoogleLoginResult.Login(user.getId());
    }

    /** 닉네임 화면에서 제출한 가입. 대기 중에 같은 이메일이나 같은 구글 계정으로 가입이 끝났으면 409다. */
    @Transactional
    public long join(GoogleSignup pending, GoogleJoinRequest request) {
        if (users.existsByEmail(pending.email())) {
            throw BusinessException.conflict("이미 가입된 이메일입니다.");
        }
        if (users.findByGoogleSub(pending.sub()).isPresent()) {
            throw BusinessException.conflict("이미 가입된 구글 계정입니다. Google로 계속하기로 로그인해 주세요.");
        }
        User user = User.registerWithGoogle(pending.email(), pending.sub(), request.nickname(), LocalDateTime.now(clock),
                request.marketingAgreed());
        try {
            return users.saveAndFlush(user).getId();
        } catch (DataIntegrityViolationException e) {
            throw BusinessException.conflict("이미 가입된 이메일입니다.");
        }
    }
}
