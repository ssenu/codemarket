package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

/** /oauth2/authorization/google?next=... 의 next를 ReturnPath로 검사해 세션에 저장한다. 구글에서 돌아오면 GoogleLogin이 꺼내 쓴다. */
public class GoogleAuthorizationRequestResolver implements OAuth2AuthorizationRequestResolver {

    private final OAuth2AuthorizationRequestResolver delegate;

    public GoogleAuthorizationRequestResolver(ClientRegistrationRepository registrations) {
        this.delegate = new DefaultOAuth2AuthorizationRequestResolver(registrations,
                OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        OAuth2AuthorizationRequest authorization = delegate.resolve(request);
        if (authorization != null) {
            String next = ReturnPath.sanitize(request.getParameter("next"));
            if (next != null) {
                request.getSession().setAttribute(GoogleLogin.NEXT_SESSION_KEY, next);
            } else if (request.getSession(false) != null) {
                request.getSession(false).removeAttribute(GoogleLogin.NEXT_SESSION_KEY);
            }
        }
        return authorization;
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String clientRegistrationId) {
        return delegate.resolve(request, clientRegistrationId);
    }
}
