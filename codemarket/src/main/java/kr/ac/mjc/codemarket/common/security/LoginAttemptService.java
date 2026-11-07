package kr.ac.mjc.codemarket.common.security;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginAttemptService {

    private final UserRepository users;
    private final Clock clock;

    public LoginAttemptService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public void recordFailure(String email) {
        if (email == null) {
            return;
        }
        users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .ifPresent(user -> user.recordLoginFailure(LocalDateTime.now(clock)));
    }

    @Transactional
    public void recordSuccess(long userId) {
        users.findById(userId).ifPresent(User::recordLoginSuccess);
    }
}
