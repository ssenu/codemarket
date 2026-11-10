package kr.ac.mjc.codemarket.common.security;

import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

/** 구글이 확인한 이메일이지만 계정이 없다. 로그인시키지 않고 닉네임 화면(/join/google)으로 보낸다(GoogleLoginHandler). */
public class GoogleSignupRequiredException extends OAuth2AuthenticationException {

    public static final String CODE = "google_signup_required";

    private final transient String sub;
    private final transient String email;

    public GoogleSignupRequiredException(String sub, String email) {
        super(new OAuth2Error(CODE));
        this.sub = sub;
        this.email = email;
    }

    public String getSub() {
        return sub;
    }

    public String getEmail() {
        return email;
    }
}
