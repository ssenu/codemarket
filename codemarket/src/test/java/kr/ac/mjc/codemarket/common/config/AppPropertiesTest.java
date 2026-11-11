package kr.ac.mjc.codemarket.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** 설정 객체를 로그에 찍어도 메일·AI API 키와 IP 해시용 값이 나오지 않는다. */
class AppPropertiesTest {

    private static AppProperties properties(String mailKey, String aiKey, String salt) {
        return new AppProperties("Codemarket", "http://localhost:8080",
                new AppProperties.Auth(false), new AppProperties.Product(false),
                new AppProperties.Fee(new BigDecimal("0.15"), new BigDecimal("0.10"), new BigDecimal("0.033"), 10_000),
                new AppProperties.Payment("mock"),
                new AppProperties.Mail("ssenu", "https://send.example.com/v1/send", mailKey, "Codemarket"),
                new AppProperties.Ai(aiKey, "claude-sonnet-5-5", new AppProperties.Ai.HourlyRate(12_000, 25_000, 45_000),
                        new AppProperties.Ai.Hours(2, 4, 8, 24), new AppProperties.Ai.DailyLimit(3, 20, 300), 4),
                new AppProperties.Security(salt),
                new AppProperties.Storage("/data/storage"),
                new AppProperties.Google("google-client-id-111", "google-secret-222"));
    }

    @Test
    void toStringHidesKeysAndSaltButKeepsTheOtherSettings() {
        AppProperties properties = properties("mail-key-123", "sk-ant-api-key-456", "salt-789");

        assertThat(properties.toString())
                .doesNotContain("mail-key-123", "sk-ant-api-key-456", "salt-789")
                .contains("apiKey=(설정됨)", "hashSalt=(설정됨)", "claude-sonnet-5-5", "https://send.example.com/v1/send",
                        "HourlyRate[beginner=12000, intermediate=25000, expert=45000]", "Hours[trivial=2, low=4, medium=8, high=24]",
                        "DailyLimit[guest=3, member=20, total=300]", "maxConcurrent=4", "root=/data/storage");
        assertThat(properties.mail().toString()).doesNotContain("mail-key-123");
        assertThat(properties.ai().toString()).doesNotContain("sk-ant-api-key-456");
        assertThat(properties.security().toString()).doesNotContain("salt-789");
        assertThat(properties.toString()).doesNotContain("google-client-id-111", "google-secret-222")
                .contains("Google[clientId=(설정됨), clientSecret=(설정됨)]");
    }

    @Test
    void emptyOrMissingSecretsAreShownAsEmpty() {
        AppProperties properties = properties("", null, " ");

        assertThat(properties.mail().toString()).contains("apiKey=(비어 있음)");
        assertThat(properties.ai().toString()).contains("apiKey=(비어 있음)");
        assertThat(properties.security().toString()).contains("hashSalt=(비어 있음)");
    }
}
