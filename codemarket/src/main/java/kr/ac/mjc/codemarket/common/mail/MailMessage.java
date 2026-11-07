package kr.ac.mjc.codemarket.common.mail;

public record MailMessage(String to, String subject, String text, String idempotencyKey) {
}
