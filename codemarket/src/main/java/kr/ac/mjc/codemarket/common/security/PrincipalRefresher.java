package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/** 닉네임이나 판매자 권한이 바뀌면 다시 로그인하지 않아도 세션에 반영한다. */
@Component
public class PrincipalRefresher {

    private final AppUserDetailsService userDetails;
    private final SecurityContextRepository contextRepository;

    public PrincipalRefresher(AppUserDetailsService userDetails, SecurityContextRepository contextRepository) {
        this.userDetails = userDetails;
        this.contextRepository = contextRepository;
    }

    public void refresh(HttpServletRequest request, HttpServletResponse response, String email) {
        UserPrincipal principal = (UserPrincipal) userDetails.loadUserByUsername(email);
        principal.eraseCredentials();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }
}
