package kr.ac.mjc.codemarket.common.markdown;

import java.util.List;
import java.util.regex.Pattern;
import org.commonmark.node.Link;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.DefaultUrlSanitizer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.html.UrlSanitizer;
import org.springframework.stereotype.Component;

/**
 * 상품 설명, 이슈 본문, 판매자 소개의 마크다운을 HTML로 바꾸는 유일한 곳(스펙 7.12).
 * 원본 HTML은 이스케이프하고, 링크 주소는 http, https, mailto만 남긴다(javascript:, data: 제거).
 * 이미지 주소는 http(s)와 업로드 파일(/files/{id})만 남긴다. 상대 주소의 /api/ 이미지를 읽는 것만으로 다운로드가 일어나 구매가 확정되는 것을 막는다.
 * 템플릿의 th:utext는 이 클래스의 결과에만 쓴다.
 * <p>
 * 한국어 강조: CommonMark는 "**40%**에서"처럼 닫는 **가 문장 부호 뒤에 있고 바로 한글이 이어지면 강조로 보지 않는다(조사를 띄어 쓰지 않는
 * 한국어에서 흔하다). 그래서 파싱 전에 문장 부호와 한글·한자·가나 사이에 놓인 * 묶음 옆에만 폭 없는 공백(U+200B)을 넣어 강조가 닫히게 하고,
 * 그린 HTML에서 U+200B를 모두 지운다. 넣는 것은 그 글자 하나뿐이라 HTML 이스케이프와 주소 검사는 그대로이고, 코드 안에 들어간 것도
 * 지울 때 사라져 원문과 같아진다. 백슬래시로 이스케이프한 \*는 건드리지 않는다.
 */
@Component
public class MarkdownRenderer {

    /** 파싱 전에 넣고 그린 뒤에 지우는 폭 없는 공백. CommonMark는 이 글자를 공백도 문장 부호도 아닌 보통 글자로 본다. */
    private static final char JOINER = '\u200B';

    private final Parser parser = Parser.builder().build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .urlSanitizer(new ImageRestrictingSanitizer(new DefaultUrlSanitizer(List.of("http", "https", "mailto"))))
            .attributeProviderFactory(context -> (node, tagName, attributes) -> {
                if (node instanceof Link) {
                    attributes.put("rel", "nofollow noopener noreferrer");
                }
            })
            .build();

    public String render(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        return renderer.render(parser.parse(joinCjkEmphasis(markdown))).replace(String.valueOf(JOINER), "");
    }

    /**
     * 별표(*) 묶음의 앞이 문장 부호이고 뒤가 한글·한자·가나면 묶음 앞에, 앞이 한글·한자·가나이고 뒤가 문장 부호면 묶음 뒤에 JOINER를 넣는다.
     * 그러면 CommonMark가 그 묶음을 강조를 닫는(앞의 경우) 또는 여는(뒤의 경우) 쪽으로도 쓸 수 있다. 다른 글자 사이의 *는 그대로 둔다.
     */
    private static String joinCjkEmphasis(String markdown) {
        if (markdown.indexOf('*') < 0) {
            return markdown;
        }
        StringBuilder out = new StringBuilder(markdown.length() + 16);
        int i = 0;
        while (i < markdown.length()) {
            if (markdown.charAt(i) != '*') {
                out.append(markdown.charAt(i));
                i++;
                continue;
            }
            int end = i;
            while (end < markdown.length() && markdown.charAt(end) == '*') {
                end++;
            }
            boolean escaped = i > 0 && markdown.charAt(i - 1) == '\\';
            int before = i > 0 ? markdown.codePointBefore(i) : -1;
            int after = end < markdown.length() ? markdown.codePointAt(end) : -1;
            boolean candidate = !escaped && before >= 0 && after >= 0;
            if (candidate && isPunctuation(before) && isCjk(after)) {
                out.append(JOINER);
            }
            out.append(markdown, i, end);
            if (candidate && isCjk(before) && isPunctuation(after)) {
                out.append(JOINER);
            }
            i = end;
        }
        return out.toString();
    }

    /** CommonMark의 문장 부호: 유니코드 P(문장 부호)와 S(기호) 분류. */
    private static boolean isPunctuation(int codePoint) {
        return switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                 Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION, Character.OTHER_PUNCTUATION,
                 Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL, Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    private static boolean isCjk(int codePoint) {
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HANGUL || script == Character.UnicodeScript.HAN
                || script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA;
    }

    private static final class ImageRestrictingSanitizer implements UrlSanitizer {

        private static final Pattern ALLOWED_IMAGE = Pattern.compile("(?i)https?://\\S+|/files/\\d+");

        private final UrlSanitizer delegate;

        ImageRestrictingSanitizer(UrlSanitizer delegate) {
            this.delegate = delegate;
        }

        @Override
        public String sanitizeLinkUrl(String url) {
            return delegate.sanitizeLinkUrl(url);
        }

        @Override
        public String sanitizeImageUrl(String url) {
            String sanitized = delegate.sanitizeImageUrl(url);
            return ALLOWED_IMAGE.matcher(sanitized).matches() ? sanitized : "";
        }
    }
}
