package kr.ac.mjc.codemarket.user.service;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.mail.MailMessage;
import org.springframework.stereotype.Component;

@Component
public class AuthMails {

    private final AppProperties properties;

    public AuthMails(AppProperties properties) {
        this.properties = properties;
    }

    public MailMessage signupCode(String email, String code, long tokenId) {
        String text = """
                %s 가입 인증 코드입니다.

                코드: %s

                10분 안에 입력해 주세요. 요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), code);
        return new MailMessage(email, "[%s] 가입 인증 코드".formatted(properties.name()), text, "signup-" + tokenId);
    }

    public MailMessage alreadyRegistered(String email, long tokenId) {
        String text = """
                이 이메일은 이미 %s에 가입되어 있습니다.

                비밀번호를 잊었다면 비밀번호 찾기를 이용해 주세요: %s/password/forgot

                요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), properties.baseUrl());
        return new MailMessage(email, "[%s] 이미 가입된 이메일입니다".formatted(properties.name()), text, "signup-" + tokenId);
    }

    public MailMessage passwordReset(String email, String token, long tokenId) {
        String text = """
                %s 비밀번호 재설정 링크입니다.

                %s/password/reset?token=%s

                30분 동안 한 번만 쓸 수 있습니다. 요청하지 않았다면 이 메일을 무시하세요.
                """.formatted(properties.name(), properties.baseUrl(), token);
        return new MailMessage(email, "[%s] 비밀번호 재설정".formatted(properties.name()), text, "reset-" + tokenId);
    }
}
