package kr.ac.mjc.codemarket.common.mail;

import static org.assertj.core.api.Assertions.assertThat;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import tools.jackson.databind.json.JsonMapper;

/** app.mail.gateway=http일 때 Spring이 HttpMailGateway를 만들 수 있는지(운영에서 앱이 시작하지 않았던 문제). */
class HttpMailGatewayWiringTest extends IntegrationTestBase {

    @Autowired
    private AppProperties properties;
    @Autowired
    private JsonMapper jsonMapper;

    @Test
    void springCanCreateTheGatewayWithItsPublicConstructor() {
        AppProperties.Mail mail = new AppProperties.Mail("http", "https://send.example.com/v1/send", "test-key-not-real", "");
        AppProperties withMail = new AppProperties(properties.name(), properties.baseUrl(), properties.auth(), properties.product(), properties.fee(),
                properties.payment(), mail, properties.ai(), properties.security(), properties.storage(), properties.google());
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            TestPropertyValues.of("app.mail.gateway=http").applyTo(context);
            context.registerBean(AppProperties.class, () -> withMail);
            context.registerBean(JsonMapper.class, () -> jsonMapper);
            context.register(HttpMailGateway.class);
            context.refresh();
            assertThat(context.getBean(MailGateway.class)).isInstanceOf(HttpMailGateway.class);
        }
    }
}
