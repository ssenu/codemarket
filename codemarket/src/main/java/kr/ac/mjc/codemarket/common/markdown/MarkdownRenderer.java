package kr.ac.mjc.codemarket.common.markdown;

import java.util.List;
import org.commonmark.node.Link;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.DefaultUrlSanitizer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.springframework.stereotype.Component;

/**
 * 상품 설명, 이슈 본문, 판매자 소개의 마크다운을 HTML로 바꾸는 유일한 곳(스펙 7.12).
 * 원본 HTML은 이스케이프하고, 링크와 이미지 주소는 http, https, mailto만 남긴다(javascript:, data: 제거).
 * 템플릿의 th:utext는 이 클래스의 결과에만 쓴다.
 */
@Component
public class MarkdownRenderer {

    private final Parser parser = Parser.builder().build();

    private final HtmlRenderer renderer = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .urlSanitizer(new DefaultUrlSanitizer(List.of("http", "https", "mailto")))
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
}
