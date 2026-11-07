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
 */
@Component
public class MarkdownRenderer {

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
        return renderer.render(parser.parse(markdown));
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
