package kr.ac.mjc.codemarket.outsourcing.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 계약서에 채우는 사용자 값은 마크다운 기호가 아니라 글자 그대로 보여야 한다(4단계 리뷰 Important-1). */
class ContractTermsTest extends IntegrationTestBase {

    @Autowired
    private ContractTerms terms;
    @Autowired
    private MarkdownRenderer markdown;

    private String html(String title, String client, String seller, String deliverables, String milestoneTitle) {
        String snapshot = terms.render(title, client, seller, 1_000_000, deliverables, 2,
                List.of(new QuoteMilestone(milestoneTitle, "설명", 1_000_000, LocalDate.of(2026, 12, 1))));
        return markdown.render(snapshot);
    }

    private String html(String deliverables) {
        return html("앱", "김민준", "이서연", deliverables, "설계");
    }

    @Test
    void anImageInTheDeliverablesIsShownAsText() {
        String html = html("![x](https://evil.example/p.png)");

        assertThat(html).doesNotContain("<img").contains("![x](https://evil.example/p.png)");
    }

    @Test
    void aLinkInAnyValueIsShownAsText() {
        assertThat(html("[약관 원문](https://phish.example)")).doesNotContain("<a ").contains("[약관 원문](https://phish.example)");
        assertThat(html("[a](https://x.example)", "김민준", "이서연", "산출물", "설계")).doesNotContain("<a ");
        assertThat(html("앱", "[a](https://x.example)", "[b](https://y.example)", "산출물", "[c](https://z.example)")).doesNotContain("<a ");
    }

    @Test
    void aMilestoneTitleCannotBecomeAHeadingOrAList() {
        String html = html("앱", "김민준", "이서연", "산출물", "# 큰 제목");
        assertThat(html).doesNotContain("큰 제목</h1>", "큰 제목</h2>").contains("<li># 큰 제목");

        String numbered = html("앱", "김민준", "이서연", "산출물", "2. 개발");
        assertThat(numbered).doesNotContain("start=").contains("<li>2. 개발");
    }

    @Test
    void theMaskMarkerStaysLiteral() {
        String html = html("a***b 그리고 c***d");

        assertThat(html).contains("a***b 그리고 c***d").doesNotContain("<em>").doesNotContain("<strong>");
    }

    @Test
    void placeholdersInsideValuesAreNotExpanded() {
        String snapshot = terms.render("{{seller}}", "{{client}}", "이서연", 1_000, "{{total}} $1 \\", 0, List.of());

        assertThat(snapshot).contains("계약명: \\{\\{seller\\}\\}", "의뢰인: \\{\\{client\\}\\}", "\\{\\{total\\}\\} $1 \\\\");
        assertThat(markdown.render(snapshot)).contains("계약명: {{seller}}", "{{total}} $1 \\");
    }

    @Test
    void newlinesStayInsideTheirListItem() {
        String html = html("첫 줄\n\n- 둘째 줄\n# 제목");

        assertThat(html).doesNotContain("제목</h1>", "<li>둘째").contains("납품물: 첫 줄 - 둘째 줄 # 제목");
    }
}
