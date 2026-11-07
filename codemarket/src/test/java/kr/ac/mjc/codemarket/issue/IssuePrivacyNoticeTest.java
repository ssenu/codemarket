package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

/** 판매자가 이슈의 공개 여부를 바꾸면 작성자에게 알린다(3단계에서 넘어온 항목). 실제로 바뀔 때만 알린다. */
class IssuePrivacyNoticeTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theAuthorIsToldWhenTheSellerChangesWhoCanSeeTheIssue() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        User author = testIssues.buyer(product, "author@example.com", "윤서준");
        long issueId = testIssues.open(product, author, IssueType.BUG, "키 하나로 여러 PC에서 인증됩니다");

        for (boolean value : new boolean[] {true, true, false}) {
            mvc.perform(post("/api/issues/" + issueId + "/private").with(user(testUsers.principal(seller))).with(csrf())
                    .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("privateIssue", value)))).andExpect(status().isOk());
        }

        List<String> notices = jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification "
                + "where type = 'ISSUE_STATUS_CHANGED' order by id", String.class);
        String link = " /products/" + product.getId() + "/issues/" + issueId;
        assertThat(notices).containsExactly(
                author.getId() + " 판매자가 'ExcelBot Pro' 이슈(#" + issueId + ")를 비공개로 바꿨습니다. 작성자, 판매자, 관리자만 볼 수 있습니다." + link,
                author.getId() + " 판매자가 'ExcelBot Pro' 이슈(#" + issueId + ")를 다시 공개했습니다." + link);
    }
}
