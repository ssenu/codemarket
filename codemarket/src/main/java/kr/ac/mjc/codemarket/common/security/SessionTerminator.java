package kr.ac.mjc.codemarket.common.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Component;

@Component
public class SessionTerminator {

    private final SessionRegistry registry;

    public SessionTerminator(SessionRegistry registry) {
        this.registry = registry;
    }

    /** 회원의 세션을 끊는다. exceptSessionId가 null이면 전부 끊는다. */
    public void expireSessions(long userId, String exceptSessionId) {
        for (Object principal : registry.getAllPrincipals()) {
            if (principal instanceof UserPrincipal user && user.getId() == userId) {
                for (SessionInformation session : registry.getAllSessions(principal, false)) {
                    if (!session.getSessionId().equals(exceptSessionId)) {
                        session.expireNow();
                    }
                }
            }
        }
    }
}
