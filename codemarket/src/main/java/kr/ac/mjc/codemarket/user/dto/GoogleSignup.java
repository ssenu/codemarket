package kr.ac.mjc.codemarket.user.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 구글로 처음 온 사람의 가입 대기. 로그인시키지 않고 세션에만 10분 동안 둔다. 닉네임 화면(/join/google)에서 제출하면 계정을 만든다.
 * 구글이 확인한 이메일일 때만 만든다. sub는 로그에 남기지 않는다.
 */
public record GoogleSignup(String sub, String email, LocalDateTime expiresAt) implements Serializable {

    public static final String SESSION_KEY = "googleSignup";
    public static final int VALID_MINUTES = 10;

    public boolean isValid(LocalDateTime now) {
        return expiresAt.isAfter(now);
    }

    @Override
    public String toString() {
        return "GoogleSignup[email=" + email + ", expiresAt=" + expiresAt + "]";
    }
}
