package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

public class TestUsers {

    public static final String PASSWORD = "password12";

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public TestUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.encoder = encoder;
        this.clock = clock;
    }

    public User create(String email, String nickname) {
        LocalDateTime now = LocalDateTime.now(clock);
        return users.save(User.register(email, encoder.encode(PASSWORD), nickname, now, false, now));
    }

    public User createSeller(String email, String nickname) {
        User user = create(email, nickname);
        sellers.save(new SellerProfile(user, SellerType.INDIVIDUAL, "소개", "자세한 소개"));
        return user;
    }

    public User createAdmin(String email, String nickname) {
        User user = create(email, nickname);
        user.grantAdmin();
        return users.save(user);
    }

    public UserPrincipal principal(User user) {
        return UserPrincipal.of(user, sellers.existsByUserId(user.getId()), false);
    }
}
