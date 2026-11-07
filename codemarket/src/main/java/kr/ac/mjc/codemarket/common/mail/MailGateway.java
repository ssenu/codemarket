package kr.ac.mjc.codemarket.common.mail;

/**
 * 메일 발송. 구현은 app.mail.gateway 설정으로 고른다. Spring의 MailSender와 다른 인터페이스다.
 * 사이트 이름이 정해지면 send.ssenu.cloud를 호출하는 구현을 추가한다.
 */
public interface MailGateway {

    void send(MailMessage message);
}
