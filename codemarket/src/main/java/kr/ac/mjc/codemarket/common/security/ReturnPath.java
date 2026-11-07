package kr.ac.mjc.codemarket.common.security;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/** 로그인 뒤 돌아갈 주소(next). 다른 사이트로 보내지 않도록 이 사이트의 경로만 받는다. */
public final class ReturnPath {

    private static final int MAX_LENGTH = 500;
    private static final Pattern PAGE_PATH = Pattern.compile("/|(/[A-Za-z0-9_-]+)+/?");

    private ReturnPath() {
    }

    /**
     * 이 사이트의 화면 경로면 그대로, 아니면 null을 돌려준다. 500자를 넘으면 받지 않는다.
     * 경로(?와 # 앞)는 "/" 또는 영문, 숫자, "_", "-"로 된 마디를 "/"로 이은 모양만 받는다(이 앱의 화면 경로는 모두 이 모양이다).
     * "/api"와 "/api/..."는 받지 않는다. 로그인 폼이 시작한 요청은 같은 출처로 보여 API 주소(다운로드 등)가 사용자 의도 없이 실행될 수 있다.
     * "//host"와 "/\host"는 다른 사이트로 해석되고, "{"와 "}"는 리다이렉트 주소 치환에서 500을 내므로 막는다.
     */
    public static String sanitize(String next) {
        if (next == null || next.isEmpty() || next.length() > MAX_LENGTH) {
            return null;
        }
        if (!next.startsWith("/") || next.startsWith("//") || next.contains("\\") || next.contains("{") || next.contains("}")) {
            return null;
        }
        for (int i = 0; i < next.length(); i++) {
            if (Character.isISOControl(next.charAt(i))) {
                return null;
            }
        }
        int end = next.length();
        int query = next.indexOf('?');
        int hash = next.indexOf('#');
        if (query >= 0) {
            end = query;
        }
        if (hash >= 0 && hash < end) {
            end = hash;
        }
        String path = next.substring(0, end);
        if (!PAGE_PATH.matcher(path).matches() || path.equals("/api") || path.startsWith("/api/")) {
            return null;
        }
        return next;
    }

    /** 로그인 실패 뒤에도 돌아갈 주소를 잃지 않도록 쿼리 문자열 조각을 만든다. 없으면 빈 문자열이다. */
    public static String queryPart(String next) {
        String safe = sanitize(next);
        return safe == null ? "" : "&next=" + URLEncoder.encode(safe, StandardCharsets.UTF_8);
    }
}
