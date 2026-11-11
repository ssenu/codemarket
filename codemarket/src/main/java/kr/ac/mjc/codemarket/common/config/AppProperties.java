package kr.ac.mjc.codemarket.common.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * application.yaml의 app.* 설정. 비밀값(메일·AI API 키, IP 해시용 값)이 들어 있는 레코드는 toString을 직접 써서
 * 값 대신 "(설정됨)" 또는 "(비어 있음)"만 보인다. 레코드가 만드는 기본 toString은 모든 값을 그대로 찍어서,
 * 설정 객체를 로그에 남기는 순간 키가 새어 나간다.
 */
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
        Storage storage,
        Google google) {

    public record Auth(boolean emailVerificationRequired) {}

    public record Product(boolean autoApprove) {}

    public record Fee(BigDecimal market, BigDecimal outsourcing, BigDecimal withholding, long minPayout) {}

    public record Payment(String gateway) {}

    public record Mail(String gateway, String apiUrl, String apiKey, String fromName) {
        @Override
        public String toString() {
            return "Mail[gateway=" + gateway + ", apiUrl=" + apiUrl + ", apiKey=" + masked(apiKey) + ", fromName=" + fromName + "]";
        }
    }

    public record Ai(String apiKey, String model, HourlyRate hourlyRate, Hours hours, DailyLimit dailyLimit,
            int maxConcurrent) {
        /** 난이도별 작업 시간(시간). */
        public record Hours(int trivial, int low, int medium, int high) {}

        /** 개발자 수준별 시급(원). */
        public record HourlyRate(long beginner, long intermediate, long expert) {}

        /** guest, member는 한 사람의 하루 저장 횟수, total은 사이트 전체의 하루 AI 호출 시도 횟수다. */
        public record DailyLimit(int guest, int member, int total) {}

        @Override
        public String toString() {
            return "Ai[apiKey=" + masked(apiKey) + ", model=" + model + ", hourlyRate=" + hourlyRate + ", hours=" + hours
                    + ", dailyLimit=" + dailyLimit + ", maxConcurrent=" + maxConcurrent + "]";
        }
    }

    public record Security(String hashSalt) {
        @Override
        public String toString() {
            return "Security[hashSalt=" + masked(hashSalt) + "]";
        }
    }

    public record Storage(String root) {}

    /** 구글 로그인 키. 환경변수 GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET으로만 받는다. 둘 다 있어야 구글 로그인을 켠다. */
    public record Google(String clientId, String clientSecret) {
        public boolean enabled() {
            return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
        }

        @Override
        public String toString() {
            return "Google[clientId=" + masked(clientId) + ", clientSecret=" + masked(clientSecret) + "]";
        }
    }

    private static String masked(String secret) {
        return secret == null || secret.isBlank() ? "(비어 있음)" : "(설정됨)";
    }
}
