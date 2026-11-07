package kr.ac.mjc.codemarket.common.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

@Component
public class LoginFailureHandler implements AuthenticationFailureHandler {

    private final LoginAttemptService loginAttempts;

    public LoginFailureHandler(LoginAttemptService loginAttempts) {
        this.loginAttempts = loginAttempts;
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        String next = ReturnPath.queryPart(request.getParameter("next"));
        if (exception instanceof LockedException) {
            response.sendRedirect("/login?locked" + next);
            return;
        }
        loginAttempts.recordFailure(request.getParameter("email"));
        response.sendRedirect("/login?error" + next);
    }
}
