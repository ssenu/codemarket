package kr.ac.mjc.codemarket.common.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 메일 발송 API 호출 모양(헤더, 본문)과 실패 처리. 로컬 HTTP 서버로 확인한다. */
class HttpMailGatewayTest {

    private static final String KEY = "test-key-not-real";

    private final JsonMapper json = JsonMapper.builder().build();
    private HttpServer server;
    private final AtomicReference<String> auth = new AtomicReference<>();
    private final AtomicReference<String> idempotency = new AtomicReference<>();
    private final AtomicReference<String> contentType = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private volatile int status = 200;
    private volatile String reply = "{\"id\":\"m_1\"}";

    @BeforeEach
    void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/send", exchange -> {
            auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            idempotency.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, out.length);
            exchange.getResponseBody().write(out);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private HttpMailGateway gateway() {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/send";
        return new HttpMailGateway(new AppProperties.Mail("http", url, KEY, ""), json, HttpClient.newHttpClient());
    }

    @Test
    void postsJsonWithBearerKeyAndIdempotencyKey() {
        gateway().send(new MailMessage("user@example.com", "인증코드", "코드: 482913", "signup-1234"));

        assertThat(auth.get()).isEqualTo("Bearer " + KEY);
        assertThat(idempotency.get()).isEqualTo("signup-1234");
        assertThat(contentType.get()).isEqualTo("application/json");
        JsonNode sent = json.readTree(body.get());
        assertThat(sent.get("to").asString()).isEqualTo("user@example.com");
        assertThat(sent.get("subject").asString()).isEqualTo("인증코드");
        assertThat(sent.get("text").asString()).isEqualTo("코드: 482913");
        assertThat(sent.size()).isEqualTo(3);
    }

    @Test
    void nonSuccessStatusFailsWithoutLeakingTheKeyOrAddress() {
        status = 401;
        reply = "{\"error\":\"invalid_api_key\"}";

        assertThatThrownBy(() -> gateway().send(new MailMessage("user@example.com", "s", "t", "k1")))
                .isInstanceOf(HttpMailGateway.MailSendException.class)
                .hasMessageContaining("status=401")
                .hasMessageContaining("invalid_api_key")
                .hasMessageNotContaining(KEY)
                .hasMessageNotContaining("user@example.com");
    }

    @Test
    void unreachableApiFails() {
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/send";
        server.stop(0);
        HttpMailGateway gateway = new HttpMailGateway(new AppProperties.Mail("http", url, KEY, ""), json, HttpClient.newHttpClient());

        assertThatThrownBy(() -> gateway.send(new MailMessage("user@example.com", "s", "t", "k2")))
                .isInstanceOf(HttpMailGateway.MailSendException.class)
                .hasMessageNotContaining(KEY);
    }

    @Test
    void missingUrlOrKeyOrPlainHttpIsRejectedAtStartup() {
        assertThatThrownBy(() -> new HttpMailGateway(new AppProperties.Mail("http", "", KEY, ""), json, HttpClient.newHttpClient()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APP_MAIL_API_URL");
        assertThatThrownBy(() -> new HttpMailGateway(new AppProperties.Mail("http", "https://send.example.com/v1/send", " ", ""), json, HttpClient.newHttpClient()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APP_MAIL_API_KEY").hasMessageNotContaining(KEY);
        assertThatThrownBy(() -> new HttpMailGateway(new AppProperties.Mail("http", "http://send.example.com/v1/send", KEY, ""), json, HttpClient.newHttpClient()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("https");
    }
}
