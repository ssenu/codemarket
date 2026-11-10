package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;
import org.springframework.security.web.session.SimpleRedirectSessionInformationExpiredStrategy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 권한의 첫 번째 단계. 공개 목록만 열어 두고 나머지는 로그인을 요구한다.
 * "내 것인가"는 서비스에서 확인한다. 이 파일은 프로젝트 리드만 고친다.
 */
@Configuration
public class SecurityConfig {

    private static final String[] PUBLIC_PAGES = {
            "/", "/home", "/market", "/products/**", "/ai/estimate", "/creators", "/creators/*",
            "/outsourcing", "/outsourcing/{id:\\d+}", "/policies/**",
            "/login", "/join", "/join/google", "/password/**", "/files/*", "/oauth2/**", "/login/oauth2/**",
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
            SessionRegistry sessionRegistry, SecurityContextRepository contextRepository,
            ObjectProvider<ClientRegistrationRepository> googleRegistrations, GoogleOidcUserService googleUsers,
            GoogleLoginHandler googleLogin) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        RequestMatcher downloads = new OrRequestMatcher(
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/products/*/versions/*/download"),
                PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/api/files/*/download"));
        // 다운로드 링크는 브라우저가 /api/ 주소를 여는 것이라, 로그인이 끊긴 채 누르면 JSON 대신 로그인 화면으로 보낸다.
        // 로그인한 뒤에는 저장된 /api/ 주소를 따라가지 않고 홈으로 간다(LoginSuccessHandler).
        RequestMatcher jsonApi = request -> api.matches(request) && !(downloads.matches(request) && DownloadFailurePage.wantsPage(request));
        AuthenticationEntryPoint loginPage = new LoginUrlAuthenticationEntryPoint("/login");
        AccessDeniedHandler errorPage = new AccessDeniedHandlerImpl();

        // 경로로 나눈다. API는 JSON, 페이지는 로그인 화면이나 오류 페이지로 보낸다. 브라우저가 연 다운로드 주소(Accept에 text/html)만 페이지로 본다.
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            if (jsonApi.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                loginPage.commence(request, response, e);
            }
        };
        AccessDeniedHandler forbidden = (request, response, e) -> {
            // 세션이 만료된 뒤의 쓰기는 CSRF 토큰이 없어 403이 되지만, 사용자에게는 로그인 요청(401)이어야 한다.
            if (e instanceof MissingCsrfTokenException && carriesDeadSession(request)) {
                unauthorized.commence(request, response, null);
            } else if (api.matches(request)) {
                ApiSecurityResponses.write(response, HttpServletResponse.SC_FORBIDDEN, "권한이 없습니다.");
            } else {
                errorPage.handle(request, response, e);
            }
        };

        // 만료되거나 종료된 세션: API는 JSON 401, 페이지는 만료 안내가 붙은 로그인 화면.
        SessionInformationExpiredStrategy pageExpired = new SimpleRedirectSessionInformationExpiredStrategy("/login?expired");
        SessionInformationExpiredStrategy expired = event -> {
            if (jsonApi.matches(event.getRequest())) {
                ApiSecurityResponses.write(event.getResponse(), HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다.");
            } else {
                pageExpired.onExpiredSessionDetected(event);
            }
        };

        http
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_PAGES).permitAll()
                        .requestMatchers(HttpMethod.HEAD, PUBLIC_PAGES).permitAll()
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
                        .expiredSessionStrategy(expired))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden));

        // 구글 로그인은 키가 있을 때만 켠다(GoogleLoginConfig). 없으면 /oauth2/** 를 처리하는 필터가 없다.
        ClientRegistrationRepository registrations = googleRegistrations.getIfAvailable();
        if (registrations != null) {
            http.oauth2Login(oauth -> oauth
                    .loginPage("/login")
                    .clientRegistrationRepository(registrations)
                    .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(new GoogleAuthorizationRequestResolver(registrations)))
                    .userInfoEndpoint(userInfo -> userInfo.oidcUserService(googleUsers))
                    // 구글 API를 부르지 않으므로 액세스 토큰을 어디에도 두지 않는다(기본은 메모리에 계속 쌓인다).
                    .authorizedClientRepository(new DiscardingAuthorizedClientRepository())
                    .successHandler(googleLogin)
                    .failureHandler(googleLogin));
        }
        return http.build();
    }

    /** 요청이 세션 쿠키를 들고 왔지만 서버에는 그 세션이 없는 경우(타임아웃 등). */
    private static boolean carriesDeadSession(HttpServletRequest request) {
        return request.getRequestedSessionId() != null && !request.isRequestedSessionIdValid();
    }
}
