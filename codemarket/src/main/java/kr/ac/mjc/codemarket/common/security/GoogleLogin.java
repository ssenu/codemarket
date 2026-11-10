package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * 구글로 확인한 회원을 폼 로그인과 같은 모양으로 세션에 로그인시킨다: UserPrincipal, 세션 ID 교체(세션 고정 방지),
 * SessionRegistry 등록(다른 기기 로그아웃·탈퇴 시 세션 끊기), 로그인 시도 기록 초기화.
 * 로그인 화면의 next는 구글로 떠나기 전에 세션에 저장해 두고(GoogleAuthorizationRequestResolver), 로그인 뒤 꺼내 쓴다.
 */
@Component
public class GoogleLogin {

    public static final String NEXT_SESSION_KEY = "googleLoginNext";

    private final AppUserDetailsService userDetails;
    private final SecurityContextRepository contextRepository;
    private final SessionRegistry sessionRegistry;
    private final LoginAttemptService loginAttempts;

    public GoogleLogin(AppUserDetailsService userDetails, SecurityContextRepository contextRepository, SessionRegistry sessionRegistry,
            LoginAttemptService loginAttempts) {
        this.userDetails = userDetails;
        this.contextRepository = contextRepository;
        this.sessionRegistry = sessionRegistry;
        this.loginAttempts = loginAttempts;
    }

    public Authentication logIn(HttpServletRequest request, HttpServletResponse response, long userId) {
        UserPrincipal principal = userDetails.loadActiveById(userId);
        principal.eraseCredentials();
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities());

        HttpSession session = request.getSession();
        sessionRegistry.removeSessionInformation(session.getId());
        String sessionId = request.changeSessionId();
        sessionRegistry.registerNewSession(sessionId, principal);

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        loginAttempts.recordSuccess(userId);
        return authentication;
    }

    /**
     * 구글 인증 뒤 로그인을 마치지 못했을 때 부른다. 필터가 세션에 저장한 구글 인증과 SessionRegistry 등록을 지우고 세션을 버린다.
     * 세션을 버리므로 저장해 둔 next도 사라진다.
     */
    public void abandon(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session == null) {
            return;
        }
        sessionRegistry.removeSessionInformation(session.getId());
        try {
            session.invalidate();
        } catch (IllegalStateException alreadyInvalid) {
            // 이미 끝난 세션이면 할 일이 없다.
        }
    }

    /** 저장해 둔 next를 꺼내고 지운다. 없으면 null이다. */
    public String takeNext(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object next = session.getAttribute(NEXT_SESSION_KEY);
        session.removeAttribute(NEXT_SESSION_KEY);
        return next instanceof String path ? ReturnPath.sanitize(path) : null;
    }
}
