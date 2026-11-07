package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.stereotype.Component;

/**
 * 로그인 폼이 next(이 사이트의 경로)를 보내면 그곳으로, 아니면 로그인 전에 열려던 페이지나 홈으로 보낸다.
 * next는 공개 페이지에서 로그인이 필요한 버튼을 눌렀을 때 api.js가 붙인다.
 */
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final LoginAttemptService loginAttempts;
    private final RequestCache requestCache = new HttpSessionRequestCache();

    public LoginSuccessHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
        setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            loginAttempts.recordSuccess(principal.getId());
        }
        String next = ReturnPath.sanitize(request.getParameter("next"));
        if (next != null) {
            requestCache.removeRequest(request, response);
            clearAuthenticationAttributes(request);
            getRedirectStrategy().sendRedirect(request, response, next);
            return;
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
