package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

/** 홈의 "외주 가능한 인기 제작자" 카드에 이슈 응답률을 보인다. 여러 명을 쿼리 한 번으로 세고, 값은 O01(IssueStatsService.forSeller)과 같다. */
class HomeCreatorResponseRateTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private IssueStatsService issueStats;

    @Test
    void creatorCardsShowTheSameResponseRateAsTheProfile() throws Exception {
        User answering = testUsers.createSeller("answering@example.com", "응답판매자");
        User silent = testUsers.createSeller("silent@example.com", "조용한판매자");
        User fresh = testUsers.createSeller("fresh@example.com", "새판매자");
        Product answeringProduct = testProducts.published(answering, "빠른 답변 상품", 10_000);
        Product silentProduct = testProducts.published(silent, "느린 답변 상품", 10_000);
        User buyer = testIssues.buyer(answeringProduct, "buyer@example.com", "김민준");
        testIssues.pay(silentProduct, buyer);
        long answered = testIssues.open(answeringProduct, buyer, IssueType.BUG, "답한 이슈");
        issueService.comment(answered, answering.getId(), false, "확인했습니다.");
        testIssues.open(silentProduct, buyer, IssueType.QUESTION, "답이 없는 이슈");
        clock.advance(Duration.ofHours(73));

        MvcResult result = mvc.perform(get("/home")).andExpect(status().isOk()).andReturn();

        @SuppressWarnings("unchecked")
        Map<Long, Integer> rates = (Map<Long, Integer>) result.getModelAndView().getModel().get("sellerResponseRates");
        assertThat(rates).containsEntry(answering.getId(), 100).containsEntry(silent.getId(), 0).doesNotContainKey(fresh.getId());
        assertThat(rates.get(answering.getId())).isEqualTo(issueStats.forSeller(answering.getId()).responseRate());
        assertThat(rates.get(silent.getId())).isEqualTo(issueStats.forSeller(silent.getId()).responseRate());
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .contains("이슈 응답 <b>100%</b>", "이슈 응답 <b>0%</b>", "새판매자");
    }

    @Test
    void noSellersMeansNoQueryInput() {
        assertThat(issueStats.responseRates(List.of())).isEmpty();
    }
}
