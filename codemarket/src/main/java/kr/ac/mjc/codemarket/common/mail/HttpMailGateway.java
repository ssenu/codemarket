package kr.ac.mjc.codemarket.common.mail;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * 메일 발송 API(app.mail.api-url, 예: https://send.ssenu.cloud/v1/send)로 보낸다. app.mail.gateway=http일 때 쓴다.
 * 요청: POST, Authorization: Bearer 키, Idempotency-Key, JSON {to, subject, text}. 2xx가 아니면 실패다.
 * 키는 환경변수로만 받고 로그·예외 메시지에 남기지 않는다. 실패는 MailDispatcher가 기록하고, 사용자는 다시 요청할 수 있다.
 */
@Component
@ConditionalOnProperty(name = "app.mail.gateway", havingValue = "http")
public class HttpMailGateway implements MailGateway {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
    private static final int MAX_ERROR_BODY = 300;

    private final URI apiUrl;
    private final String apiKey;
    private final JsonMapper jsonMapper;
    private final HttpClient client;

    /** 생성자가 둘(테스트용 포함)이라 Spring이 쓸 생성자를 지정한다. 없으면 기본 생성자를 찾다가 앱이 시작하지 않는다. */
    @Autowired
    public HttpMailGateway(AppProperties properties, JsonMapper jsonMapper) {
        this(properties.mail(), jsonMapper, HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    }

    HttpMailGateway(AppProperties.Mail mail, JsonMapper jsonMapper, HttpClient client) {
        if (mail == null || isBlank(mail.apiUrl()) || isBlank(mail.apiKey())) {
            throw new IllegalStateException("app.mail.gateway=http에는 app.mail.api-url과 app.mail.api-key(환경변수 APP_MAIL_API_URL, APP_MAIL_API_KEY)가 필요합니다.");
        }
        this.apiUrl = URI.create(mail.apiUrl().strip());
        if (!"https".equals(apiUrl.getScheme()) && !"localhost".equals(apiUrl.getHost()) && !"127.0.0.1".equals(apiUrl.getHost())) {
            throw new IllegalStateException("app.mail.api-url은 https여야 합니다: " + apiUrl);
        }
        this.apiKey = mail.apiKey().strip();
        this.jsonMapper = jsonMapper;
        this.client = client;
    }

    @Override
    public void send(MailMessage message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("to", message.to());
        body.put("subject", message.subject());
        body.put("text", message.text());
        HttpRequest request = HttpRequest.newBuilder(apiUrl)
                .timeout(REQUEST_TIMEOUT)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", message.idempotencyKey())
                .POST(HttpRequest.BodyPublishers.ofString(jsonMapper.writeValueAsString(body)))
                .build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new MailSendException("메일 API에 연결하지 못했습니다: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MailSendException("메일 발송이 중단되었습니다.", e);
        }
        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new MailSendException("메일 API가 실패를 돌려줬습니다: status=" + status + " body=" + shorten(response.body()), null);
        }
    }

    private static String shorten(String body) {
        if (body == null) {
            return "";
        }
        String oneLine = body.replaceAll("\s+", " ").strip();
        return oneLine.length() <= MAX_ERROR_BODY ? oneLine : oneLine.substring(0, MAX_ERROR_BODY) + "...";
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** 메일 API 호출 실패. 메시지에 키나 받는 사람 주소를 넣지 않는다. */
    public static class MailSendException extends RuntimeException {
        public MailSendException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
