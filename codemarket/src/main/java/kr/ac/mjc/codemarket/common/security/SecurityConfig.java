package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 권한의 첫 번째 단계. 공개 목록만 열어 두고 나머지는 로그인을 요구한다.
 * "내 것인가"는 서비스에서 확인한다. 이 파일은 프로젝트 리드만 고친다.
 */
@Configuration
public class SecurityConfig {

    private static final String[] PUBLIC_PAGES = {
            "/", "/market", "/products/**", "/ai/estimate", "/creators", "/creators/*",
            "/outsourcing", "/outsourcing/{id:\\d+}", "/policies/**",
            "/login", "/join", "/password/**", "/files/*",
            "/css/**", "/js/**", "/images/**", "/favicon.ico", "/error", "/error/**"
    };

    private static final String[] PUBLIC_POST_APIS = {"/api/auth/**", "/api/ai/estimates"};

    private static final String[] PUBLIC_GET_APIS = {"/api/products/*/reviews", "/api/sellers/*/reviews"};

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, LoginSuccessHandler loginSuccess, LoginFailureHandler loginFailure,
            SessionRegistry sessionRegistry, SecurityContextRepository contextRepository) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        AuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandler errorPage = new AccessDeniedHandlerImpl();

        // Accept 헤더와 관계없이 경로로만 나눈다. API는 JSON, 페이지는 로그인 화면이나 오류 페이지로 보낸다.
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                loginPage.commence(request, response, e);
            }
        };
        AccessDeniedHandler forbidden = (request, response, e) -> {
            if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "권한이 없습니다.");
            } else {
                errorPage.handle(request, response, e);
            }
        };

        http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_APIS).permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_APIS).permitAll()
                        .requestMatchers("/seller/**", "/api/seller/**").hasRole("SELLER")
                        .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler(loginSuccess)
                        .failureHandler(loginFailure)
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/"))
                .securityContext(context -> context.securityContextRepository(contextRepository))
                .sessionManagement(session -> session
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredUrl("/login?expired"))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }
}
