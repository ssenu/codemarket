package kr.ac.mjc.codemarket.common.security;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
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
        User user = users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .filter(User::isActive)
                .orElseThrow(() -> new UsernameNotFoundException("user not found"));
        boolean seller = sellers.existsByUserId(user.getId());
        return UserPrincipal.of(user, seller, user.isLocked(LocalDateTime.now(clock)));
    }
}
