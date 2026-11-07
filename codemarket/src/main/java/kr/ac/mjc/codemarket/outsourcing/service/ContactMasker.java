package kr.ac.mjc.codemarket.outsourcing.service;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 결제가 끝난 계약이 없는 곳에서 연락처를 가린다(스펙 7.5). 전화번호, 이메일, 계좌번호, 외부 메신저 ID와 메신저 링크를 "***"로 바꾼다.
 * 원문은 저장하지 않으므로 부르는 쪽은 결과만 저장한다. 가리는 규칙은 이 클래스 한곳에만 둔다.
 * <p>
 * 원문이 남지 않아 잘못 가리면 되돌릴 수 없다. 그래서 날짜, 금액, 시각, 짧은 번호는 건드리지 않고,
 * "카카오 API"처럼 메신저 이름 뒤에 오는 낱말은 숫자나 기호(@ . _ # -)가 있거나 "아이디", "ID", ":"가 붙었을 때만 ID로 본다.
 * 영어 "line"은 "line 300"처럼 코드 이야기에 흔해서 "line ID", "line:"처럼 이름표가 붙을 때만 메신저 이름으로 본다
 * (한글 "라인"과 line.me 링크는 가린다). signal·tg 뒤의 콜론은 이름표로 치지 않고, line 뒤의 콜론은 뒤따르는 낱말에 영문자가 있을 때만 ID로 본다(looksLikeId).
 * 띄어 쓴 @는 잘 알려진 메일 도메인 앞에서만 이메일로 본다(EMAIL). 숫자 목록 속의 15xx 쌍은 대표번호로 보지 않는다(REPRESENTATIVE).
 * <p>
 * 전각 숫자(０１０), 동그라미 숫자(①), 전각 ＠로 피해 가지 못하게 먼저 NFKC로 접어서 찾는다. 다만 접은 결과가 ASCII이고 원래보다 길지
 * 않은 글자만 접는다. 그래서 한글 낱자(ㅋ, ㅠ)는 그대로이고, 접으면 길어지는 글자(⑩ → 10, ㎏ → kg)도 그대로라 결과는 원문보다 길어지지 않는다.
 * 하나라도 가렸으면 이렇게 접은 글에 "***"를 넣어 돌려주고(① → 1처럼 접힌 글자가 남는다), 가린 것이 없으면 원문을 그대로 돌려준다.
 * <p>
 * 모든 정규식은 입력 길이에 비례하는 시간에 끝나야 한다(5,000자 요청 본문). 공백은 한 수량자만 먹게 하거나 소유 수량자(*+)로 받고,
 * 반복되는 묶음은 재귀 깊이가 길이에 비례하지 않게 글자 묶음 하나로 펴거나 소유 수량자로 받는다.
 * <p>
 * 알려진 한계: 숫자를 한 자씩 띄운 번호(0 1 0 1 2 ...), 띄어 쓴 계좌번호, 메신저 이름 뒤의 영문자만 있는 낱말(카톡 salonkim),
 * 숫자 사이에 0폭 공백(U+200B)을 끼운 번호, 띄어 쓴 @ 뒤의 잘 알려지지 않은 도메인(salon @ mysite.kr), 이름표 없이 signal·tg 뒤에 쓴
 * 영문자만 있는 ID(tg: salonkim)는 가리지 않는다. 숫자만 있는 ID(카톡 1234)는 규칙대로 가린다. 다만 "line:" 뒤의 영문자 없는 ID(line: 12345678, line: @1234, line: 12_34)는 줄 번호와 구별할 수 없어 가리지 않는다.
 * 받아들인 오탐: 옆에 다른 숫자 묶음이 없는 "1600 1200 해상도"는 대표번호로 보고 가리고, "line: foo"의 foo는 ID로 보고 가린다.
 */
public final class ContactMasker {

    public static final String MASK = "***";

    /** text는 가린 뒤의 글, masked는 하나라도 가렸는지다. masked가 false이면 text는 원문 그대로다. */
    public record Result(String text, boolean masked) {
    }

    private static final Pattern MESSENGER_LINK = Pattern.compile(
            "(?i)(?:https?://)?(?:www\\.)?(?:open\\.kakao\\.com|pf\\.kakao\\.com|qr\\.kakao\\.com|kko\\.to|t\\.me|telegram\\.me|discord\\.gg"
                    + "|discord(?:app)?\\.com/(?:users|invite)|instagram\\.com|line\\.me|wa\\.me)/\\S+");

    /** 띄어 쓴 @ 뒤에서도 메일 주소로 보는 잘 알려진 메일 도메인. */
    private static final List<String> MAIL_DOMAINS = List.of("gmail.com", "naver.com", "daum.net", "hanmail.net", "kakao.com", "nate.com",
            "outlook.com", "hotmail.com", "icloud.com", "yahoo.com");

    private static final String DOMAIN = "[a-z0-9-][a-z0-9.-]*\\.[a-z]{2,}";

    /**
     * 이메일. 붙여 쓴 @는 어느 도메인이든 찾는다. "골뱅이", "(at)", "[at]"은 양옆을 띄워도 찾는다. 띄어 쓴 @(salon @ gmail.com)는
     * 행렬 곱(x @ self.weights) 같은 코드와 헷갈리므로 잘 알려진 메일 도메인(MAIL_DOMAINS) 앞에서만 찾는다.
     * 아이디는 낱말 처음에서만 시작하게 해서(lookbehind) 긴 낱말을 위치마다 다시 훑지 않고, 도메인은 글자 묶음 하나로 펴서 점이 많아도 재귀하지 않는다.
     */
    private static final Pattern EMAIL = Pattern.compile(
            "(?i)(?<![a-z0-9._%+-])[a-z0-9._%+-]++(?:@" + DOMAIN
                    + "|\\h*+(?:골뱅이|\\(at\\)|\\[at\\])\\h*+" + DOMAIN
                    + "|\\h*+@\\h*+(?:" + MAIL_DOMAINS.stream().map(Pattern::quote).collect(Collectors.joining("|")) + ")(?![a-z0-9-]))");

    /** 숫자 사이 구분자: -, ., /, _ (양옆 공백 허용) 또는 공백. 공백은 소유 수량자라 되돌아가며 다시 나누지 않는다. */
    private static final String SEP = "(?:\\h*+[-./_]\\h*+|\\s++)";

    /**
     * 휴대전화(+82 포함), 지역번호, 070·050 번호. 휴대전화는 가운데와 끝 네 자리를 두 자리씩 나눠 써도 된다(010 12 34 56 78).
     * 숫자와 점 바로 뒤(버전 3.02.123.4567)나 밑줄 바로 뒤(파일 이름 screenshot_02_1234_5678.png)에서는 시작하지 않는다.
     */
    private static final Pattern PHONE = Pattern.compile(
            "(?<![\\d+_])(?<!\\d\\.)(?:"
                    + "(?:\\+82" + SEP + "?|0)1[016789]" + SEP + "?(?:\\d{3,4}|\\d{2}" + SEP + "\\d{2})" + SEP + "?(?:\\d{4}|\\d{2}" + SEP + "\\d{2})"
                    + "|0(?:2|[3-6][1-5]|70|50[2-8]?)(?:\\h*+\\)\\h*+|" + SEP + ")?\\d{3,4}" + SEP + "?\\d{4}"
                    + ")(?!\\d|\\.\\d)");

    /**
     * 1588 같은 전국 대표번호(15xx, 16xx, 18xx. 연도 범위 1990-2000은 두지 않는다). 금액(15000000)과 헷갈리지 않게 가운데에 -, . 이나
     * 공백이 있어야 하고, 글자 수(1800/2000자)와 헷갈리지 않게 /와 _는 구분자로 보지 않으며, 뒤에 단위(1500 2000원, 1800 1900년)가 붙으면 두지 않는다.
     * 공백으로만 나눈 쌍은 앞이나 뒤에 공백을 사이에 두고 두 자리 이상의 숫자 묶음이 또 있으면 숫자 목록(해상도 1600 1200 800 600)으로 보고 두지 않는다.
     * 받아들인 오탐: 옆에 다른 숫자 묶음이 없는 "1600 1200 해상도"는 대표번호처럼 가린다.
     */
    private static final Pattern REPRESENTATIVE = Pattern.compile(
            "(?<!\\d)(?<!\\d\\.)1[568]\\d{2}(?:\\h*+[-.]\\h*+\\d{4}|(?<!\\d{2}\\h{1,50}\\d{4})\\h++\\d{4}(?!\\h++\\d{2}))"
                    + "(?!\\d|\\.\\d|\\h*+[원만천억년])");

    /** 한글로 읽은 휴대전화(공일공 1234 5678, 영일영 일이삼사 ...). 낱말을 잘못 가리지 않게 공일·영일 뒤에 숫자가 아홉 자 이상 이어질 때만 본다. */
    private static final Pattern KOREAN_PHONE = Pattern.compile(
            "[공영]일(?:(?:\\h?[-./_]\\h?|\\s)?[공영일이삼사오육칠팔구\\d]){9,}+");

    /**
     * 메신저 이름 뒤의 ID. 이름과 ID 사이(이름표, 콜론, 조사)의 공백은 각각 앞 토큰 뒤에서 소유 수량자로 한 번만 먹어서
     * 공백이 길어도 나누는 방법을 다시 세지 않는다. 영문 이름은 뒤에 영문자나 숫자가 붙으면(instagram.com의 insta) 이름으로 보지 않는다.
     */
    private static final Pattern MESSENGER_ID = Pattern.compile(
            "(?iu)(?<![\\p{L}\\d])(카카오톡|카톡|카카오|라인|텔레그램|텔레|디스코드|인스타그램|인스타|위챗|스카이프|시그널"
                    + "|(?:kakaotalk|kakao|telegram|discord|instagram|insta|wechat|skype|signal|tg"
                    + "|line(?=\\s*+(?:아이디|계정|id(?![a-z\\d])|[:：])))(?![a-z\\d]))"
                    + "(\\s*+(?:(?:아이디|계정|id(?![a-z\\d]))\\s*+)?(?:[:：]\\s*+)?(?:(?:은|는|이|가|으로|로)\\s*+)?)"
                    + "(@?[a-z0-9][a-z0-9._#-]{2,})");

    /** 영어 낱말로도 흔한 메신저 이름. 이 이름 뒤의 콜론은 ID 이름표가 아니다(looksLikeId). */
    private static final Set<String> COMMON_ENGLISH_NAMES = Set.of("line", "signal", "tg");

    /** 하이픈으로 나눈 숫자 묶음. 숫자가 모두 10~16자리일 때만 계좌번호로 본다(날짜 2026-11-08은 8자리). */
    private static final Pattern DIGIT_GROUPS = Pattern.compile("(?<![\\d-])\\d{2,6}(?:-\\d{2,8}){1,3}(?![\\d-])");

    private static final Pattern DIGIT_RUN = Pattern.compile("(?<!\\d)\\d{10,16}(?!\\d)");

    private ContactMasker() {
    }

    public static Result mask(String text) {
        if (text == null || text.isEmpty()) {
            return new Result(text, false);
        }
        Masking masking = new Masking(fold(text));
        masking.apply(MESSENGER_LINK, m -> MASK);
        masking.apply(EMAIL, m -> MASK);
        masking.apply(KOREAN_PHONE, m -> MASK);
        masking.apply(PHONE, m -> MASK);
        masking.apply(REPRESENTATIVE, m -> MASK);
        masking.apply(MESSENGER_ID, m -> looksLikeId(m) ? m.group(1) + m.group(2) + MASK : null);
        masking.apply(DIGIT_GROUPS, m -> {
            long digits = m.group().chars().filter(Character::isDigit).count();
            return digits >= 10 && digits <= 16 ? MASK : null;
        });
        masking.apply(DIGIT_RUN, m -> MASK);
        return masking.changed ? new Result(masking.text, true) : new Result(text, false);
    }

    /** ASCII가 아닌 글자 가운데 NFKC로 접어서 ASCII가 되고 길어지지 않는 것만 접는다(０ → 0, ＠ → @, ① → 1, 전각 공백 → 공백). */
    private static String fold(String text) {
        StringBuilder out = new StringBuilder(text.length());
        text.codePoints().forEach(cp -> {
            String original = Character.toString(cp);
            if (cp < 0x80) {
                out.append(original);
                return;
            }
            String folded = Normalizer.normalize(original, Normalizer.Form.NFKC);
            boolean ascii = !folded.isEmpty() && folded.chars().allMatch(c -> c < 0x80);
            out.append(ascii && folded.length() <= original.length() ? folded : original);
        });
        return out.toString();
    }

    /**
     * 메신저 이름 뒤의 낱말을 ID로 볼지. "아이디", "계정", "ID" 이름표가 붙거나, 낱말에 숫자나 기호(@ . _ # -)가 있으면 ID다.
     * 콜론(:)은 한글 이름과 다른 영문 이름 뒤에서는 이름표지만, 영어 낱말로 흔한 line·signal·tg 뒤에서는 이름표가 아니다
     * (signal: SIGTERM, tg: deploy). line은 이름표나 콜론이 붙어야 이름으로 잡히므로(MESSENGER_ID), 콜론 뒤 낱말에 영문자가 있으면 ID로 보고
     * 숫자만 있으면 줄 번호로 보고 둔다(line: salonkim은 가리고 error on line: 300은 둔다).
     */
    private static boolean looksLikeId(Matcher m) {
        String name = m.group(1).toLowerCase(Locale.ROOT);
        String connector = m.group(2).toLowerCase(Locale.ROOT);
        String id = m.group(3);
        boolean marked = id.startsWith("@") || id.chars().anyMatch(c -> Character.isDigit(c) || "._#-".indexOf(c) >= 0);
        boolean idLabel = connector.contains("아이디") || connector.contains("id") || connector.contains("계정");
        boolean colon = connector.contains(":") || connector.contains("：");
        if (idLabel) {
            return true;
        }
        if (!COMMON_ENGLISH_NAMES.contains(name)) {
            return marked || colon;
        }
        if (name.equals("line")) {
            return id.chars().anyMatch(Character::isLetter);
        }
        return marked;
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
