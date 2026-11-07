package kr.ac.mjc.codemarket.common.security;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 로그인 뒤 돌아갈 주소(next). 다른 사이트로 보내지 않도록 이 사이트의 경로만 받는다. */
public final class ReturnPath {

    private static final int MAX_LENGTH = 500;

    private ReturnPath() {
    }

    /** "/"로 시작하는 이 사이트의 경로면 그대로, 아니면 null을 돌려준다. "//host"와 "/\host"는 다른 사이트로 해석되므로 막는다. */
    public static String sanitize(String next) {
        if (next == null || next.isEmpty() || next.length() > MAX_LENGTH) {
            return null;
        }
        if (!next.startsWith("/") || next.startsWith("//") || next.contains("\\")) {
            return null;
        }
        for (int i = 0; i < next.length(); i++) {
            if (Character.isISOControl(next.charAt(i))) {
                return null;
            }
        }
        return next;
    }

    /** 로그인 실패 뒤에도 돌아갈 주소를 잃지 않도록 쿼리 문자열 조각을 만든다. 없으면 빈 문자열이다. */
    public static String queryPart(String next) {
        String safe = sanitize(next);
        return safe == null ? "" : "&next=" + URLEncoder.encode(safe, StandardCharsets.UTF_8);
    }
}
