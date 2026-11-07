package kr.ac.mjc.codemarket.user.service;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.common.error.BusinessException;

public final class PasswordPolicy {

    /** BCrypt는 72바이트까지만 쓴다. */
    private static final int MAX_BYTES = 72;
    private static final int MIN_LENGTH = 8;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        boolean ok = password != null
                && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES
                && password.chars().anyMatch(c -> Character.isLetter(c) && c < 128)
                && password.chars().anyMatch(Character::isDigit);
        if (!ok) {
            throw BusinessException.badRequest("비밀번호는 영문과 숫자를 포함해 8자 이상, 72바이트 이하여야 합니다.");
        }
    }
}
