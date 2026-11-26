package kr.ac.mjc.codemarket.common.web;

/**
 * 좁은 화면(720px 이하)의 하단 탭 바에서 켜질 탭. 요청 경로로 정한다(스펙 2026-11-26-mobile-tabbar-design.md "켜지는 탭").
 * 표에 없는 경로(알림, 정책, 오류 화면 등)는 null이라 어느 탭도 켜지지 않는다.
 */
public final class NavTab {

    public static final String HOME = "home";
    public static final String MARKET = "market";
    public static final String OUTSOURCING = "outsourcing";
    public static final String AI = "ai";
    public static final String CHAT = "chat";
    public static final String ME = "me";

    private NavTab() {
    }

    /** path는 컨텍스트 경로를 뺀 요청 경로("/market")다. 로그인 전에는 AI 견적이 따로 탭을 가지고, 로그인하면 외주 탭에 든다. */
    public static String of(String path, boolean signedIn) {
        if (path == null) {
            return null;
        }
        if (path.equals("/") || path.equals("/home")) {
            return HOME;
        }
        if (under(path, "/market") || under(path, "/products") || under(path, "/checkout")) {
            return MARKET;
        }
        if (under(path, "/ai")) {
            return signedIn ? OUTSOURCING : AI;
        }
        if (under(path, "/outsourcing") || under(path, "/contracts") || under(path, "/creators")) {
            return OUTSOURCING;
        }
        if (under(path, "/chat")) {
            return CHAT;
        }
        if (under(path, "/me") || under(path, "/seller") || under(path, "/admin")) {
            return ME;
        }
        return null;
    }

    /** "/market"과 "/market/..."는 맞고 "/marketing"은 아니다. */
    private static boolean under(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
