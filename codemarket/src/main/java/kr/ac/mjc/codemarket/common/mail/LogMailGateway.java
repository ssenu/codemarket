package kr.ac.mjc.codemarket.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 개발용. 보내는 대신 로그에 남긴다. 인증 코드는 docker compose logs app에서 확인한다. */
@Component
@ConditionalOnProperty(name = "app.mail.gateway", havingValue = "log", matchIfMissing = true)
public class LogMailGateway implements MailGateway {

    private static final Logger log = LoggerFactory.getLogger(LogMailGateway.class);

    @Override
    public void send(MailMessage message) {
        log.info("[개발용 메일] to={} subject={}\n{}", message.to(), message.subject(), message.text());
    }
}
