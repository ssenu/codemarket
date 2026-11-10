package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Component;

/**
 * 로그인 폼이 next(이 사이트의 경로)를 보내면 그곳으로, 아니면 로그인 전에 열려던 페이지나 홈(/home)으로 보낸다.
 * next는 공개 페이지에서 로그인이 필요한 버튼을 눌렀을 때 api.js가 붙인다.
 */
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final LoginAttemptService loginAttempts;
    private final RequestCache requestCache = new HttpSessionRequestCache();

    public LoginSuccessHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
        setDefaultTargetUrl("/home");
        setRequestCache(requestCache);
    }

    /**
     * 필터 체인은 로그인 전에 열려던 GET을 /api/** 까지 모두 세션에 저장한다.
     * 그대로 따라가면 다른 사이트의 링크나 이미지가 낸 API 주소(다운로드 등)를 로그인 직후 사용자가 연 것처럼 실행하게 된다.
     * 저장된 주소가 next와 같은 기준(ReturnPath)을 통과하지 못하면 지우고 기본 주소(/home)로 보낸다.
     */
    private void dropUnsafeSavedRequest(HttpServletRequest request, HttpServletResponse response) {
        SavedRequest saved = requestCache.getRequest(request, response);
        if (saved == null) {
            return;
        }
        String redirect = saved.getRedirectUrl();
        String contextPath = request.getContextPath();
        String path = null;
        try {
            java.net.URI uri = java.net.URI.create(redirect);
            String rawPath = uri.getRawPath() == null ? "" : uri.getRawPath();
            if (!contextPath.isEmpty() && rawPath.startsWith(contextPath)) {
                rawPath = rawPath.substring(contextPath.length());
            }
            path = rawPath + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
        } catch (IllegalArgumentException ignored) {
            // 해석할 수 없는 주소는 안전하지 않은 것으로 본다.
        }
        if (ReturnPath.sanitize(path) == null) {
            requestCache.removeRequest(request, response);
        }
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof UserPrincipal principal) {
            loginAttempts.recordSuccess(principal.getId());
        }
        redirectAfterLogin(request, response, authentication, request.getParameter("next"));
    }

    /** 로그인 뒤 이동. 구글 로그인(GoogleLoginHandler)도 세션에 저장해 둔 next로 같은 규칙을 따른다. */
    public void redirectAfterLogin(HttpServletRequest request, HttpServletResponse response, Authentication authentication, String rawNext)
            throws ServletException, IOException {
        String next = ReturnPath.sanitize(rawNext);
        if (next != null) {
            requestCache.removeRequest(request, response);
            clearAuthenticationAttributes(request);
            getRedirectStrategy().sendRedirect(request, response, next);
            return;
        }
        dropUnsafeSavedRequest(request, response);
        super.onAuthenticationSuccess(request, response, authentication);
    }
}
