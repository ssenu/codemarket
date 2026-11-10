package kr.ac.mjc.codemarket.common.security;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final Clock clock;

    public AppUserDetailsService(UserRepository users, SellerProfileRepository sellers, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.clock = clock;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        User user = users.findByEmail(User.normalizeEmail(email))
                .filter(User::isActive)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
        boolean seller = sellers.existsByUserId(user.getId());
        return UserPrincipal.of(user, seller, user.isLocked(LocalDateTime.now(clock)));
    }

    /**
     * 구글처럼 비밀번호 없이 확인한 로그인에 쓴다. 비밀번호 실패로 걸린 잠금은 따지지 않는다(성공하면 기록이 풀린다).
     */
    public UserPrincipal loadActiveById(long userId) {
        User user = users.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
        return UserPrincipal.of(user, sellers.existsByUserId(user.getId()), false);
    }
}
