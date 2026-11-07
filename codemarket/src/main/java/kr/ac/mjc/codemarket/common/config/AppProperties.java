package kr.ac.mjc.codemarket.common.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(
        String name,
        String baseUrl,
        Auth auth,
        Product product,
        Fee fee,
        Payment payment,
        Mail mail,
        Ai ai,
        Security security,
        Storage storage) {

    public record Auth(boolean emailVerificationRequired) {}

    public record Product(boolean autoApprove) {}

    public record Fee(BigDecimal market, BigDecimal outsourcing, BigDecimal withholding, long minPayout) {}

    public record Payment(String gateway) {}

    public record Mail(String gateway, String apiUrl, String apiKey, String fromName) {}

    public record Ai(String apiKey, String model, long dayRate, Days days, DailyLimit dailyLimit) {
        public record Days(int low, int medium, int high) {}

        public record DailyLimit(int guest, int member) {}
    }

    public record Security(String hashSalt) {}

    public record Storage(String root) {}
}
