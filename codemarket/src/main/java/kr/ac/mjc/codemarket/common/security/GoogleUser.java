package kr.ac.mjc.codemarket.common.security;

import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** 이 사이트 계정과 이어진 구글 사용자. 로그인 직후 GoogleLoginHandler가 UserPrincipal로 바꾸므로 세션에 남지 않는다. */
public class GoogleUser extends DefaultOidcUser {

    private final long userId;

    public GoogleUser(OidcUser google, long userId) {
        super(google.getAuthorities(), google.getIdToken(), google.getUserInfo());
        this.userId = userId;
    }

    public long getUserId() {
        return userId;
    }
}
