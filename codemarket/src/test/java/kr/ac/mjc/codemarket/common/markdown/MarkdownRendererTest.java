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
    void onlyExternalAndUploadedImagesKeepTheirSource() {
        assertThat(renderer.render("![x](/api/products/1/versions/2/download)")).contains("src=\"\"").doesNotContain("/api/");
        assertThat(renderer.render("![x][r]\n\n[r]: /api/x")).contains("src=\"\"").doesNotContain("/api/");
        assertThat(renderer.render("![x](data:image/png;base64,AAAA)")).contains("src=\"\"").doesNotContain("data:");
        assertThat(renderer.render("![x](/files/3)")).contains("src=\"/files/3\"");
        assertThat(renderer.render("![x](HTTPS://cdn.example.com/a.png)")).contains("src=\"HTTPS://cdn.example.com/a.png\"");
        assertThat(renderer.render("![x](/files/3/../../api/x)")).doesNotContain("/api/");
    }

    @Test
    void autolinksAndReferenceLinksAreSanitizedToo() {
        assertThat(renderer.render("<javascript:alert(1)>")).contains("href=\"\"").doesNotContainIgnoringCase("href=\"javascript");
        assertThat(renderer.render("[r]\n\n[r]: javascript:alert(1)")).doesNotContainIgnoringCase("javascript:").contains("href=\"\"");
    }

    @Test
    void relativeLinksStayLinks() {
        assertThat(renderer.render("[상품](/products/1)")).contains("href=\"/products/1\"");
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

    /** 사용자가 붙여 넣은 U+200B는 파싱 전에 지운다. 그 글자만 있는 입력은 빈 문단이 아니라 빈 결과다. */
    @Test
    void zeroWidthSpacesTypedByTheUserAreStrippedBeforeParsing() {
        assertThat(renderer.render("\u200B")).isEmpty();
        assertThat(renderer.render("\u200B\u200B \n")).isEmpty();
        assertThat(renderer.render("**40%**\u200B에서")).isEqualTo("<p><strong>40%</strong>에서</p>\n");
        assertThat(renderer.render("[a](/\u200B/x)")).isEqualTo(renderer.render("[a](//x)"));
        assertThat(renderer.render("`a\u200Bb`")).isEqualTo("<p><code>ab</code></p>\n");
    }

    @Test
    void linkUrlsContainingTheTriggerPatternAreEmittedUnchangedAndStillChecked() {
        assertThat(renderer.render("[a](https://x.com/%**가)")).contains("href=\"https://x.com/%**가\"");
        assertThat(renderer.render("![x](/files/1%**가)")).contains("src=\"\"");
    }

    /** CommonMark만으로는 닫는 **가 문장 부호 뒤에 있고 바로 한글이 이어지면 강조가 되지 않는다. */
    @Test
    void koreanTextRightAfterEmphasisEndingInPunctuationStillGetsEmphasis() {
        assertThat(renderer.render("매출이 **40%**에서 50%로 늘었습니다")).isEqualTo("<p>매출이 <strong>40%</strong>에서 50%로 늘었습니다</p>\n");
        assertThat(renderer.render("이건**\"인용\"**입니다")).isEqualTo("<p>이건<strong>&quot;인용&quot;</strong>입니다</p>\n");
        assertThat(renderer.render("*\"강조\"*이다")).isEqualTo("<p><em>&quot;강조&quot;</em>이다</p>\n");
        assertThat(renderer.render("**(필수)**항목과 **v2.3.1**에서")).isEqualTo("<p><strong>(필수)</strong>항목과 <strong>v2.3.1</strong>에서</p>\n");
        assertThat(renderer.render("日本**「語」**です")).isEqualTo("<p>日本<strong>「語」</strong>です</p>\n");
    }

    @Test
    void emphasisThatAlreadyWorkedAndLiteralAsterisksAreUnchanged() {
        assertThat(renderer.render("**굵게**입니다")).isEqualTo("<p><strong>굵게</strong>입니다</p>\n");
        assertThat(renderer.render("2**10 and 3**4")).isEqualTo("<p>2<strong>10 and 3</strong>4</p>\n");
        assertThat(renderer.render("**a** \"**b**\"")).isEqualTo("<p><strong>a</strong> &quot;<strong>b</strong>&quot;</p>\n");
        assertThat(renderer.render("함수(*args, **kwargs)를 씁니다")).isEqualTo("<p>함수(*args, **kwargs)를 씁니다</p>\n");
        assertThat(renderer.render("별표(*)를 누르세요")).isEqualTo("<p>별표(*)를 누르세요</p>\n");
    }

    /** 이스케이프한 별표는 글자 그대로, 코드 안은 원문 그대로다. 넣었던 폭 없는 공백은 결과 어디에도 남지 않는다. */
    @Test
    void escapedAsterisksAndCodeStayExactlyAsWritten() {
        assertThat(renderer.render("\\*\\*40%\\*\\*에서")).isEqualTo("<p>**40%**에서</p>\n");
        assertThat(renderer.render("`**40%**에서`")).isEqualTo("<p><code>**40%**에서</code></p>\n");
        assertThat(renderer.render("```\n합계 **40%**에서\n```")).isEqualTo("<pre><code>합계 **40%**에서\n</code></pre>\n");
        assertThat(renderer.render("**40%**에서 `a%**b`와 **\"c\"**다")).doesNotContain("\u200B");
    }

    /** 강조가 닫히게 된 뒤에도 그 안의 HTML, 위험한 링크와 이미지는 그대로 무력하다. */
    @ParameterizedTest
    @ValueSource(strings = {
            "**<script>alert(1)</script>**에서",
            "**<img src=x onerror=alert(1)>%**에서",
            "**[링크](javascript:alert(1))**에서",
            "**[링크](data:text/html;base64,PHNjcmlwdD4=)**에서",
            "**![x](/api/products/1/versions/2/download)**에서",
            "**<javascript:alert(1)>**에서",
            "**\"><svg onload=alert(1)>**에서"})
    void dangerousInputInsideKoreanEmphasisStaysHarmless(String markdown) {
        String html = renderer.render(markdown);
        assertThat(html).contains("<strong>").doesNotContain("<script", "<img src=\"x\"", "<svg", "\u200B", "/api/")
                .doesNotContainIgnoringCase("href=\"javascript", "href=\"data:");
    }
}
