package kr.ac.mjc.codemarket.common.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * DB 저장이 끝난 뒤 비동기로 보낸다. 메일 서버가 느려도 요청이 멈추지 않고,
 * 응답 시간으로 가입 여부를 알아낼 수 없다. 실패하면 사용자가 다시 요청할 수 있다.
 */
@Component
public class MailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(MailDispatcher.class);

    private final MailGateway gateway;

    public MailDispatcher(MailGateway gateway) {
        this.gateway = gateway;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(MailRequested event) {
        try {
            gateway.send(event.message());
        } catch (RuntimeException e) {
            log.error("Mail send failed: key={}", event.message().idempotencyKey(), e);
        }
    }
}
