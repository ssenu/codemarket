package kr.ac.mjc.codemarket.common.markdown;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MarkdownRendererTest {

    private final MarkdownRenderer renderer = new MarkdownRenderer();

    @Test
    void rendersCommonMarkdown() {
        String html = renderer.render("## 주요 기능\n- 녹화\n- **일괄** 처리\n\n`code`");
        assertThat(html).contains("<h2>주요 기능</h2>", "<li>녹화</li>", "<strong>일괄</strong>", "<code>code</code>");
    }

    @Test
    void rawHtmlIsEscaped() {
        assertThat(renderer.render("<script>alert(1)</script>")).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(renderer.render("안녕 <img src=x onerror=alert(1)>")).doesNotContain("<img").contains("&lt;img");
        assertThat(renderer.render("```\n<b>굵게</b>\n```")).contains("<pre><code>&lt;b&gt;굵게&lt;/b&gt;");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[눌러 보세요](javascript:alert(1))",
            "[눌러 보세요](JaVaScRiPt:alert(1))",
            "[눌러 보세요](&#106;avascript:alert(1))",
            "[눌러 보세요](data:text/html;base64,PHNjcmlwdD4=)",
            "[눌러 보세요](vbscript:msgbox(1))"})
    void dangerousLinksLoseTheirAddress(String markdown) {
        String html = renderer.render(markdown);
        assertThat(html).contains("href=\"\"").doesNotContainIgnoringCase("script:").doesNotContain("data:");
    }

    @Test
    void dangerousImageSourcesAreRemoved() {
        assertThat(renderer.render("![그림](javascript:alert(1))")).contains("src=\"\"").doesNotContain("javascript");
    }

    @Test
    void safeLinksStayAndOpenWithoutReferrer() {
        assertThat(renderer.render("[사이트](https://example.com/a?b=1)"))
                .contains("<a rel=\"nofollow noopener noreferrer\" href=\"https://example.com/a?b=1\">사이트</a>");
        assertThat(renderer.render("[메일](mailto:help@example.com)")).contains("href=\"mailto:help@example.com\"");
        assertThat(renderer.render("![화면](https://example.com/shot.png)")).contains("src=\"https://example.com/shot.png\"");
    }

    @Test
    void emptyInputGivesEmptyHtml() {
        assertThat(renderer.render(null)).isEmpty();
        assertThat(renderer.render("  \n ")).isEmpty();
    }
}
