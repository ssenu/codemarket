package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.dto.MyIssueView;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 내 정보(U01)의 내 이슈 탭과 구매 내역의 "이슈 남기기". */
class MyIssuesTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;

    private User seller;
    private User buyer;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private ResultActions open(User user) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(user)))).andExpect(status().isOk());
    }

    @SuppressWarnings("unchecked")
    private List<MyIssueView> myIssues(User user) throws Exception {
        return (List<MyIssueView>) open(user).andReturn().getModelAndView().getModel().get("myIssues");
    }

    private void move(long issueId, IssueStatus status, Long versionId) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, versionId, null));
    }

    @Test
    void myIssuesAreListedNewestFirstWithStatusAndComments() throws Exception {
        ProductVersion v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        long resolved = testIssues.open(product, buyer, IssueType.BUG, "시트 이름에 공백이 있으면 멈춤");
        issueService.comment(resolved, seller.getId(), false, "고쳤습니다.");
        move(resolved, IssueStatus.ACKNOWLEDGED, null);
        move(resolved, IssueStatus.IN_PROGRESS, null);
        move(resolved, IssueStatus.RESOLVED, v1.getId());
        long privateOne = testIssues.open(product, buyer, IssueType.QUESTION, "보안 문의");
        issueService.changePrivacy(privateOne, seller.getId(), false, true);
        User other = testIssues.buyer(product, "other@example.com", "서지우");
        testIssues.open(product, other, IssueType.ENHANCEMENT, "다른 사람의 이슈");

        assertThat(myIssues(buyer)).extracting(MyIssueView::id).containsExactly(privateOne, resolved);
        open(buyer).andExpect(content().string(allOf(
                containsString("data-tab=\"issues\""),
                containsString("href=\"#issues\""),
                containsString("시트 이름에 공백이 있으면 멈춤"),
                containsString("v1.0.0에서 해결됨"),
                containsString("댓글 1"),
                containsString("#i-lock"), containsString("</svg> 비공개"),
                containsString("href=\"/products/" + product.getId() + "/issues/" + resolved + "\""),
                not(containsString("다른 사람의 이슈")))));
    }

    @Test
    void emptyTabAndPurchaseCardsOfferToReportAnIssue() throws Exception {
        open(buyer).andExpect(content().string(allOf(
                containsString("아직 남긴 이슈가 없습니다."),
                containsString("href=\"/products/" + product.getId() + "/issues#new\""))));

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        open(refunded).andExpect(content().string(not(containsString("/issues#new"))));
    }

    @Test
    void issueOfAHiddenProductBoughtThenRefundedIsShownWithoutALink() throws Exception {
        User refunded = testUsers.create("refunded@example.com", "환불회원");
        long orderId = testIssues.pay(product, refunded);
        long issueId = testIssues.open(product, refunded, IssueType.BUG, "환불 전에 남긴 이슈");
        purchases.refund(orderId, refunded.getId());
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hide();
        products.save(hidden);

        assertThat(myIssues(refunded)).extracting(MyIssueView::canOpen).containsExactly(false);
        open(refunded).andExpect(content().string(allOf(
                containsString("환불 전에 남긴 이슈"),
                containsString("상품이 내려가 더는 볼 수 없습니다"),
                not(containsString("/issues/" + issueId + "\"")))));
        assertThat(myIssues(buyer)).isEmpty();
    }
}
