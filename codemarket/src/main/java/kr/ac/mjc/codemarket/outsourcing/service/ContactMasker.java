package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 결제가 끝난 계약이 없는 곳에서 연락처를 가린다(스펙 7.5). 전화번호, 이메일, 계좌번호, 외부 메신저 ID와 메신저 링크를 "***"로 바꾼다.
 * 원문은 저장하지 않으므로 부르는 쪽은 결과만 저장한다. 가리는 규칙은 이 클래스 한곳에만 둔다.
 * <p>
 * 원문이 남지 않아 잘못 가리면 되돌릴 수 없다. 그래서 날짜, 금액, 시각, 짧은 번호는 건드리지 않고,
 * "카카오 API"처럼 메신저 이름 뒤에 오는 낱말은 숫자나 기호(@ . _ # -)가 있거나 "아이디", "ID", ":"가 붙었을 때만 ID로 본다.
 * 영어 "line"은 "line 300"처럼 코드 이야기에 흔해서 메신저 이름으로 보지 않는다(한글 "라인"과 line.me 링크는 가린다).
 */
public final class ContactMasker {

    public static final String MASK = "***";

    /** text는 가린 뒤의 글, masked는 하나라도 가렸는지다. */
    public record Result(String text, boolean masked) {
    }

    private static final Pattern MESSENGER_LINK = Pattern.compile(
            "(?i)(?:https?://)?(?:www\\.)?(?:open\\.kakao\\.com|pf\\.kakao\\.com|qr\\.kakao\\.com|t\\.me|telegram\\.me|discord\\.gg"
                    + "|discord(?:app)?\\.com/(?:users|invite)|instagram\\.com|line\\.me|wa\\.me)/\\S+");

    private static final Pattern EMAIL = Pattern.compile("(?i)[a-z0-9._%+-]+@[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\.[a-z]{2,}");

    /** 휴대전화(+82 포함), 지역번호, 070·050 번호, 1588 같은 대표번호. 숫자 사이에 -, ., 공백이 있어도 된다. */
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\d+])(?:(?:\\+82[-.\\s]?|0)1[016789]|0(?:2|[3-6][1-5]|70|50[2-8]?))[-.\\s)]?\\d{3,4}[-.\\s]?\\d{4}(?!\\d)"
                    + "|(?<!\\d)1[5-9]\\d{2}-\\d{4}(?!\\d)");

    private static final Pattern MESSENGER_ID = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d])(카카오톡|카톡|카카오|kakaotalk|kakao|라인|텔레그램|텔레|telegram|디스코드|discord|인스타그램|인스타|instagram|insta"
                    + "|위챗|wechat|스카이프|skype)"
                    + "(\\s*(?:아이디|id|계정)?\\s*[:：]?\\s*(?:은|는|이|가|으로|로)?\\s*)"
                    + "(@?[a-z0-9][a-z0-9._#-]{2,})");

    /** 하이픈으로 나눈 숫자 묶음. 숫자가 모두 10~16자리일 때만 계좌번호로 본다(날짜 2026-11-08은 8자리). */
    private static final Pattern DIGIT_GROUPS = Pattern.compile("(?<![\\d-])\\d{2,6}(?:-\\d{2,8}){1,3}(?![\\d-])");

    private static final Pattern DIGIT_RUN = Pattern.compile("(?<!\\d)\\d{10,16}(?!\\d)");

    private ContactMasker() {
    }

    public static Result mask(String text) {
        if (text == null || text.isEmpty()) {
            return new Result(text, false);
        }
        Masking masking = new Masking(text);
        masking.apply(MESSENGER_LINK, m -> MASK);
        masking.apply(EMAIL, m -> MASK);
        masking.apply(PHONE, m -> MASK);
        masking.apply(MESSENGER_ID, m -> looksLikeId(m) ? m.group(1) + m.group(2) + MASK : null);
        masking.apply(DIGIT_GROUPS, m -> {
            long digits = m.group().chars().filter(Character::isDigit).count();
            return digits >= 10 && digits <= 16 ? MASK : null;
        });
        masking.apply(DIGIT_RUN, m -> MASK);
        return new Result(masking.text, masking.changed);
    }

    private static boolean looksLikeId(Matcher m) {
        String connector = m.group(2).toLowerCase(Locale.ROOT);
        String id = m.group(3);
        boolean marked = id.startsWith("@") || id.chars().anyMatch(c -> Character.isDigit(c) || "._#-".indexOf(c) >= 0);
        boolean labelled = connector.contains("아이디") || connector.contains("id") || connector.contains("계정")
                || connector.contains(":") || connector.contains("：");
        return marked || labelled;
    }

    private static final class Masking {

        private String text;
        private boolean changed;

        private Masking(String text) {
            this.text = text;
        }

        /** replacement가 null을 돌려주면 그 부분은 그대로 둔다. */
        private void apply(Pattern pattern, Function<Matcher, String> replacement) {
            Matcher m = pattern.matcher(text);
            StringBuilder out = new StringBuilder();
            while (m.find()) {
                String value = replacement.apply(m);
                if (value == null) {
                    m.appendReplacement(out, Matcher.quoteReplacement(m.group()));
                } else {
                    changed = true;
                    m.appendReplacement(out, Matcher.quoteReplacement(value));
                }
            }
            m.appendTail(out);
            text = out.toString();
        }
    }
}
