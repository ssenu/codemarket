package kr.ac.mjc.codemarket.support;

import java.time.Clock;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@TestConfiguration
public class TestSupportConfig {

    @Bean
    @Primary
    public MutableClock testClock() {
        return new MutableClock();
    }

    @Bean
    public DatabaseCleaner databaseCleaner(JdbcTemplate jdbc) {
        return new DatabaseCleaner(jdbc);
    }

    @Bean
    public TestUsers testUsers(UserRepository users, SellerProfileRepository sellers, PasswordEncoder encoder, Clock clock) {
        return new TestUsers(users, sellers, encoder, clock);
    }
}
