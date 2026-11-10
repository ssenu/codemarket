package kr.ac.mjc.codemarket.common.security;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

/**
 * 구글 로그인 등록. 키(app.google.*, 환경변수 GOOGLE_CLIENT_ID와 GOOGLE_CLIENT_SECRET)가 둘 다 있을 때만 만든다.
 * Spring Boot의 spring.security.oauth2.client.registration.* 은 빈 client-id로 시작에 실패하므로 쓰지 않는다.
 * 이 빈이 없으면 SecurityConfig가 oauth2Login을 켜지 않고, 로그인·가입 화면도 구글 버튼을 숨긴다.
 * <p>
 * 비밀 주의: ClientRegistration을 로그에 남기지 않는다(Spring의 toString이 client secret을 그대로 찍는다).
 * 같은 이유로 운영에서 org.springframework.security 로그를 DEBUG로 켜지 않는다.
 */
@Configuration
public class GoogleLoginConfig {

    public static final String REGISTRATION_ID = "google";

    @Bean
    @Conditional(KeysPresent.class)
    public ClientRegistrationRepository googleClientRegistrations(AppProperties properties) {
        AppProperties.Google google = properties.google();
        return new InMemoryClientRegistrationRepository(CommonOAuth2Provider.GOOGLE.getBuilder(REGISTRATION_ID)
                .clientId(google.clientId())
                .clientSecret(google.clientSecret())
                .scope("openid", "email", "profile")
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .build());
    }

    static class KeysPresent implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return Binder.get(context.getEnvironment()).bind("app.google", AppProperties.Google.class)
                    .map(AppProperties.Google::enabled)
                    .orElse(false);
        }
    }
}
