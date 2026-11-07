package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 이슈 응답률(스펙 7.3), 평균 해결 시간, 열린 이슈 수와 M02 판매자 카드·이슈 탭. */
class IssueStatsTest extends IntegrationTestBase {

    @Autowired
    private IssueStatsService stats;
    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private ProductRepository products;

    private User seller;
    private User buyer;
    private User admin;
    private Product product;
    private ProductVersion v1;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private long open(String title) {
        return testIssues.open(product, buyer, IssueType.BUG, title);
    }

    private void sellerReplies(long issueId) {
        issueService.comment(issueId, seller.getId(), false, "확인했습니다.");
    }

    private void move(long issueId, IssueStatus status) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, status == IssueStatus.RESOLVED ? v1.getId() : null, null));
    }

    private void resolve(long issueId) {
        move(issueId, IssueStatus.ACKNOWLEDGED);
        move(issueId, IssueStatus.IN_PROGRESS);
        move(issueId, IssueStatus.RESOLVED);
    }

    private void advanceHours(long hours) {
        clock.advance(Duration.ofHours(hours));
    }

    @Test
    void responseRateCountsFirstRepliesWithin72HoursAmongAnsweredOrOverdueIssues() {
        long a = open("10시간 만에 답함");
        long b = open("80시간 만에 답함");
        long c = open("답하지 않고 72시간 지남");
        long f = open("정확히 72시간에 답함");
        long h = open("상태만 바꾸고 답하지 않음");
        advanceHours(10);
        sellerReplies(a);
        issueService.comment(c, admin.getId(), true, "관리자 댓글은 판매자 답변이 아닙니다.");
        move(h, IssueStatus.ACKNOWLEDGED);
        advanceHours(18);
        open("정확히 72시간 전에 등록됨");
        advanceHours(44);
        sellerReplies(f);
        advanceHours(8);
        sellerReplies(b);
        advanceHours(10);
        open("등록 10시간째, 아직 집계 전");
        long e = open("1시간 만에 답함");
        advanceHours(1);
        sellerReplies(e);
        advanceHours(9);

        Product other = testProducts.published(testUsers.createSeller("other@example.com", "이서연"), "다른 판매자 상품", 10_000);
        testIssues.open(other, testIssues.buyer(other, "b2@example.com", "구매자2"), IssueType.BUG, "다른 판매자의 이슈");

        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.answered()).isEqualTo(3);
        assertThat(result.eligible()).isEqualTo(7);
        assertThat(result.responseRate()).as("3 / 7 = 42.8%%는 버린다").isEqualTo(42);
        assertThat(result.responseRateLabel()).isEqualTo("42%");
        assertThat(result.openCount()).isEqualTo(8);

        long hidden = open("보안 문제");
        issueService.changePrivacy(hidden, seller.getId(), false, true);
        sellerReplies(hidden);
        IssueStats withPrivate = stats.forSeller(seller.getId());
        assertThat(withPrivate.openCount()).as("O01은 공개 화면이라 비공개 이슈는 열린 이슈 수에 넣지 않는다").isEqualTo(8);
        assertThat(withPrivate.eligible()).as("응답률은 판매자가 답한 비공개 이슈도 포함한다").isEqualTo(8);
        assertThat(withPrivate.answered()).as("판매자가 답한 비공개 이슈도 답한 이슈에 든다").isEqualTo(4);

        Product hiddenProduct = testProducts.published(seller, "숨긴 상품", 10_000);
        testIssues.open(hiddenProduct, testIssues.buyer(hiddenProduct, "b3@example.com", "구매자3"), IssueType.BUG, "숨긴 상품의 이슈");
        assertThat(stats.forSeller(seller.getId()).openCount()).as("공개된 상품의 이슈만 센다").isEqualTo(9);
        Product reloaded = products.findById(hiddenProduct.getId()).orElseThrow();
        reloaded.hide();
        products.save(reloaded);
        assertThat(stats.forSeller(seller.getId()).openCount()).as("숨긴 상품의 이슈는 O01에서 빠진다").isEqualTo(8);
    }

    @Test
    void averageResolveTimeUsesIssuesResolvedInTheLast90Days() {
        long old = open("오래전에 해결");
        advanceHours(24);
        resolve(old);
        clock.advance(Duration.ofDays(95));

        long twoDays = open("2일 만에 해결");
        long threeDaysAndQuarter = open("3.25일 만에 해결");
        long rejected = open("반려");
        advanceHours(48);
        resolve(twoDays);
        advanceHours(30);
        resolve(threeDaysAndQuarter);
        issueService.changeStatus(rejected, seller.getId(), false, new StatusRequest(IssueStatus.REJECTED, null, "재현되지 않습니다."));

        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.avgResolveDays()).as("(2 + 3.25) / 2 = 2.625").isEqualByComparingTo(new BigDecimal("2.6"));
        assertThat(result.avgResolveLabel()).isEqualTo("2.6일");
        assertThat(result.openCount()).isZero();
    }

    @Test
    void sellerWithoutIssuesShowsDashes() {
        IssueStats result = stats.forSeller(seller.getId());
        assertThat(result.responseRate()).isNull();
        assertThat(result.avgResolveDays()).isNull();
        assertThat(result.responseRateLabel()).isEqualTo("-");
        assertThat(result.avgResolveLabel()).isEqualTo("-");

        open("방금 올라온 이슈");
        assertThat(stats.forSeller(seller.getId()).responseRate()).as("72시간이 지나기 전에는 집계하지 않는다").isNull();
        assertThat(new IssueStats(null, 0, 0, new BigDecimal("0.4"), 0).avgResolveLabel()).isEqualTo("1일 미만");
    }

    @Test
    void productPageShowsOpenIssueCountAndSellerMetrics() throws Exception {
        long answered = open("답한 이슈");
        sellerReplies(answered);
        open("열린 이슈");
        long closed = open("반려한 이슈");
        issueService.changeStatus(closed, seller.getId(), false, new StatusRequest(IssueStatus.REJECTED, null, "중복입니다."));

        mvc.perform(get("/products/" + product.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/products/" + product.getId() + "/issues\""),
                        containsString("2 열림"),
                        containsString("이슈 응답률 <b>100%</b>"),
                        containsString("평균 해결 <b>-</b>"),
                        containsString("href=\"/creators/" + seller.getId() + "\""))));
    }

    @Test
    void withdrawnSellersCardHasNoProfileLink() throws Exception {
        User leaving = testUsers.createSeller("leaving@example.com", "떠나는판매자");
        Product left = testProducts.published(leaving, "남은 상품", 10_000);
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        mvc.perform(get("/products/" + left.getId()).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("탈퇴한 회원"),
                        not(containsString("/creators/" + leaving.getId())))));
    }
}
