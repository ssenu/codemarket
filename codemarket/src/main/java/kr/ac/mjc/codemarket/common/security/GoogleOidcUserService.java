package kr.ac.mjc.codemarket.common.security;

import kr.ac.mjc.codemarket.user.service.GoogleAccountService;
import kr.ac.mjc.codemarket.user.service.GoogleLoginResult;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

/**
 * 구글이 돌려준 사용자(sub, email, email_verified)를 이 사이트 계정으로 바꾼다. 규칙은 GoogleAccountService에 있다.
 * 로그인할 계정이 없으면 예외로 끝내 인증을 만들지 않는다. 가입 대기와 거부는 GoogleLoginHandler가 실패로 받아 처리한다.
 */
@Component
public class GoogleOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    public static final String UNVERIFIED_EXISTING = "google_unverified_existing";
    public static final String UNVERIFIED_NEW = "google_unverified_new";
    public static final String UNVERIFIED_LOCAL = "google_unverified_local";
    public static final String OTHER_GOOGLE = "google_other_account";
    public static final String INACTIVE = "google_inactive";
    public static final String FAILED = "google_failed";

    private final OidcUserService delegate = new OidcUserService();
    private final GoogleAccountService accounts;

    public GoogleOidcUserService(GoogleAccountService accounts) {
        this.accounts = accounts;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest request) {
        return resolve(delegate.loadUser(request));
    }

    public OidcUser resolve(OidcUser google) {
        GoogleLoginResult result;
        try {
            result = accounts.resolve(google.getSubject(), google.getEmail(), Boolean.TRUE.equals(google.getEmailVerified()));
        } catch (DataIntegrityViolationException e) {
            // 같은 구글 계정으로 동시에 연결하면 한쪽만 저장된다. 다시 누르면 연결된 계정으로 들어간다.
            throw new OAuth2AuthenticationException(FAILED);
        }
        return switch (result) {
            case GoogleLoginResult.Login login -> new GoogleUser(google, login.userId());
            case GoogleLoginResult.SignupRequired signup -> throw new GoogleSignupRequiredException(signup.sub(), signup.email());
            case GoogleLoginResult.Rejected rejected -> throw new OAuth2AuthenticationException(switch (rejected.reason()) {
                case UNVERIFIED_EXISTING -> UNVERIFIED_EXISTING;
                case UNVERIFIED_NEW -> UNVERIFIED_NEW;
                case UNVERIFIED_LOCAL -> UNVERIFIED_LOCAL;
                case OTHER_GOOGLE -> OTHER_GOOGLE;
                case INACTIVE -> INACTIVE;
                case INVALID_EMAIL -> FAILED;
            });
        };
    }
}
