package kr.ac.mjc.codemarket.common.mail;

/**
 * 메일 발송. 구현은 app.mail.gateway 설정으로 고른다. Spring의 MailSender와 다른 인터페이스다.
 * log: 로그에 남긴다(개발). http: 메일 발송 API로 보낸다(HttpMailGateway).
 */
public interface MailGateway {

    void send(MailMessage message);
}
