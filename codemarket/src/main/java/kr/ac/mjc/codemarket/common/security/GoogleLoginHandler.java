package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.user.dto.GoogleSignup;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * 구글에서 돌아온 뒤의 처리.
 * 성공: 구글 사용자를 UserPrincipal로 바꿔 폼 로그인과 같은 세션을 만들고, 저장해 둔 next(없으면 저장된 요청이나 /home)로 보낸다.
 * 가입 대기: 세션에 GoogleSignup(10분)만 두고 닉네임 화면으로. 거부: 이유를 붙여 로그인 화면으로.
 */
@Component
public class GoogleLoginHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

    private final GoogleLogin googleLogin;
    private final LoginSuccessHandler loginSuccess;
    private final Clock clock;

    public GoogleLoginHandler(GoogleLogin googleLogin, LoginSuccessHandler loginSuccess, Clock clock) {
        this.googleLogin = googleLogin;
        this.loginSuccess = loginSuccess;
        this.clock = clock;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        // 여기 오기 전에 필터가 구글 인증(OAuth2AuthenticationToken)을 세션에 저장해 두었다. 로그인을 마치지 못하면 그 세션을 버린다.
        if (!(authentication.getPrincipal() instanceof GoogleUser google)) {
            googleLogin.abandon(request);
            response.sendRedirect("/login?google=failed");
            return;
        }
        Authentication login;
        try {
            login = googleLogin.logIn(request, response, google.getUserId());
        } catch (RuntimeException e) {
            // 그사이 탈퇴한 계정 등. 반쯤 로그인된 세션을 남기지 않는다.
            googleLogin.abandon(request);
            response.sendRedirect("/login?google=failed");
            return;
        }
        loginSuccess.redirectAfterLogin(request, response, login, googleLogin.takeNext(request));
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        if (exception instanceof GoogleSignupRequiredException signup) {
            request.getSession().setAttribute(GoogleSignup.SESSION_KEY, new GoogleSignup(signup.getSub(), signup.getEmail(),
                    LocalDateTime.now(clock).plusMinutes(GoogleSignup.VALID_MINUTES)));
            response.sendRedirect("/join/google");
            return;
        }
        String code = exception instanceof OAuth2AuthenticationException oauth ? oauth.getError().getErrorCode() : "";
        String query = switch (code) {
            case GoogleOidcUserService.UNVERIFIED_EXISTING -> "google=unverified";
            case GoogleOidcUserService.UNVERIFIED_NEW -> "google=unverified-new";
            case GoogleOidcUserService.UNVERIFIED_LOCAL -> "google=unverified-local";
            case GoogleOidcUserService.OTHER_GOOGLE -> "google=other";
            // 탈퇴한 계정 등은 폼 로그인과 같은 문구로 알린다.
            case GoogleOidcUserService.INACTIVE -> "error";
            default -> "google=failed";
        };
        response.sendRedirect("/login?" + query + nextQuery(request));
    }

    /** 로그인 화면으로 돌아가도 next를 잃지 않는다. 세션의 값은 그대로 두어 다시 누르면 같은 곳으로 간다. */
    private static String nextQuery(HttpServletRequest request) {
        var session = request.getSession(false);
        Object next = session == null ? null : session.getAttribute(GoogleLogin.NEXT_SESSION_KEY);
        return next instanceof String path ? ReturnPath.queryPart(path) : "";
    }
}
