package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 상품 이슈 화면(M03): 누구나 읽고, 비공개 이슈는 가리고, 구매자·판매자·작성자에게 알맞은 버튼만 보인다. */
class IssuePageTest extends IntegrationTestBase {

    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;

    private User seller;
    private User author;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long bugId;
    private long questionId;
    private long resolvedId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        author = testIssues.buyer(product, "author@example.com", "윤서준");
        bugId = issueService.create(product.getId(), author.getId(), false, new CreateIssueRequest(IssueType.BUG, "정렬하면 멈춥니다",
                "**재현 방법**\n\n<script>alert(1)</script>\n\n![다운로드](/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download)",
                "Windows 11", v1.getId())).id();
        questionId = testIssues.open(product, author, IssueType.QUESTION, "맥에서도 쓸 수 있나요");
        resolvedId = testIssues.open(product, author, IssueType.ENHANCEMENT, "CSV 내보내기를 넣어 주세요");
        move(resolvedId, IssueStatus.ACKNOWLEDGED);
        move(resolvedId, IssueStatus.IN_PROGRESS);
        move(resolvedId, IssueStatus.RESOLVED);
    }

    private void move(long issueId, IssueStatus status) {
        issueService.changeStatus(issueId, seller.getId(), false, new StatusRequest(status, status == IssueStatus.RESOLVED ? v1.getId() : null, null));
    }

    private String list() {
        return "/products/" + product.getId() + "/issues";
    }

    private String detail(long issueId) {
        return list() + "/" + issueId;
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, User user) {
        return request.with(user(testUsers.principal(user)));
    }

    private IssueListPage page(MockHttpServletRequestBuilder request) throws Exception {
        return (IssueListPage) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("page");
    }

    private IssueDetail issue(MockHttpServletRequestBuilder request) throws Exception {
        return (IssueDetail) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("issue");
    }

    @Test
    void anyoneReadsOpenIssuesWithMaskedBuyerNames() throws Exception {
        mvc.perform(get(list()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("ExcelBot Pro"),
                        containsString("이슈 응답률"),
                        containsString("2 열림"),
                        containsString("열림 2"), containsString("닫힘 1"), containsString("전체 3"),
                        containsString("정렬하면 멈춥니다"), containsString("맥에서도 쓸 수 있나요"),
                        not(containsString("CSV 내보내기를 넣어 주세요")),
                        containsString("윤**"), not(containsString("윤서준")),
                        containsString("구매 인증"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "/issues\""),
                        not(containsString("id=\"new-issue\"")),
                        containsString("이슈를 고르면 내용이 여기에 보입니다."),
                        containsString("href=\"/products/" + product.getId() + "#versions\""),
                        containsString("/js/issues.js"))));
    }

    @Test
    void stateAndTypeFiltersAndBadParametersFallBackToOpen() throws Exception {
        mvc.perform(get(list()).param("state", "closed"))
                .andExpect(content().string(allOf(containsString("CSV 내보내기를 넣어 주세요"), containsString("v1.0.0에서 해결"),
                        not(containsString("정렬하면 멈춥니다")))));

        IssueListPage questions = page(get(list()).param("state", "all").param("type", "QUESTION"));
        assertThat(questions.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId);
        assertThat(questions.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 1", "닫힘 0", "전체 1");
        assertThat(questions.types()).extracting(IssueListPage.Filter::url).containsExactly(
                list() + "?state=all&type=BUG&type=QUESTION", list() + "?state=all&type=ENHANCEMENT&type=QUESTION", list() + "?state=all");

        IssueListPage fallback = page(get(list()).param("state", "nope").param("type", "PRAISE").param("page", "abc"));
        assertThat(fallback.query().state()).isEqualTo("open");
        assertThat(fallback.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId, bugId);
    }

    @Test
    void detailShowsSafeMarkdownAndTheStatusHistory() throws Exception {
        issueService.comment(bugId, seller.getId(), false, "재현했습니다. **이번 주**에 고치겠습니다.");
        move(bugId, IssueStatus.ACKNOWLEDGED);

        mvc.perform(get(detail(bugId)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>정렬하면 멈춥니다 · 이슈 · ExcelBot Pro"),
                        containsString("#" + bugId),
                        containsString("v1.0.0"), containsString("Windows 11"),
                        containsString("<strong>재현 방법</strong>"),
                        containsString("&lt;script&gt;alert(1)&lt;/script&gt;"),
                        not(containsString("<script>alert(1)")),
                        not(containsString("src=\"/api/")),
                        containsString("<strong>이번 주</strong>"),
                        containsString("badge badge-primary\">판매자"),
                        containsString("<b>박지훈</b>님이 <span>상태를 확인됨으로 바꿨습니다.</span>"),
                        containsString("list-item selected"),
                        containsString("href=\"/login?next=/products/" + product.getId() + "/issues/" + bugId + "\""),
                        not(containsString("id=\"comment-body\"")),
                        not(containsString("판매자 도구")),
                        not(containsString("작성자가 한 번 다시 열 수 있어요")))));
    }

    @Test
    void buyerGetsTheFormWithApprovedVersionsEvenWhileTheProductIsUnderReview() throws Exception {
        testProducts.pendingVersion(product, "2.0.0");

        mvc.perform(as(get(list()), author))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"new-issue\""),
                        containsString("data-modal-open=\"new-issue\""),
                        containsString("v1.0.0 (최신)"),
                        not(containsString("2.0.0")),
                        containsString("윤서준"),
                        not(containsString("href=\"/products/" + product.getId() + "\"")))));
        mvc.perform(get(list())).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(bugId)), testUsers.create("stranger@example.com", "구경꾼"))).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(bugId)), author)).andExpect(status().isOk()).andExpect(content().string(containsString("id=\"comment-body\"")));
    }

    @Test
    void membersWithoutPurchaseSeeAHintAndTheSellerSeesTools() throws Exception {
        mvc.perform(as(get(detail(bugId)), testUsers.create("stranger@example.com", "구경꾼")))
                .andExpect(content().string(allOf(
                        containsString("이 상품을 구매한 회원만 이슈를 남길 수 있어요"),
                        containsString("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다."),
                        not(containsString("id=\"new-issue\"")))));

        mvc.perform(as(get(detail(bugId)), seller))
                .andExpect(content().string(allOf(
                        containsString("판매자 도구"),
                        containsString("data-status=\"ACKNOWLEDGED\""),
                        containsString("비공개로 바꾸기"),
                        containsString("id=\"reject-reason\""),
                        containsString("id=\"comment-body\""),
                        containsString("윤**"),
                        not(containsString("data-modal-open=\"new-issue\"")))));

        move(bugId, IssueStatus.ACKNOWLEDGED);
        move(bugId, IssueStatus.IN_PROGRESS);
        testProducts.pendingVersion(product, "2.0.0");
        IssueDetail forSeller = issue(as(get(detail(bugId)), seller));
        assertThat(forSeller.canResolve()).isTrue();
        assertThat(forSeller.resolveOptions()).extracting(IssueListPage.VersionOption::label).containsExactly("v1.0.0 (최신)");
    }

    @Test
    void privateIssueIsLeftOutForOutsidersAndMissingInDetail() throws Exception {
        issueService.changePrivacy(questionId, seller.getId(), false, true);
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");

        // 비회원과 다른 구매자: 목록 줄, 필터 개수, 머리의 열림 수, M02의 열림 수 모두에서 빠진다.
        for (MockHttpServletRequestBuilder outsider : List.of(get(list()), as(get(list()), otherBuyer))) {
            IssueListPage outside = page(outsider);
            assertThat(outside.rows()).extracting(IssueListPage.Row::id).containsExactly(bugId);
            assertThat(outside.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 1", "닫힘 1", "전체 2");
            assertThat(outside.product().openCount()).isEqualTo(1);
        }
        IssueListPage questions = page(get(list()).param("state", "all").param("type", "QUESTION"));
        assertThat(questions.rows()).isEmpty();
        assertThat(questions.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 0", "닫힘 0", "전체 0");
        mvc.perform(get(list())).andExpect(content().string(allOf(not(containsString("#i-lock")), not(containsString("#" + questionId)),
                not(containsString("맥에서도 쓸 수 있나요")))));
        mvc.perform(get("/products/" + product.getId())).andExpect(content().string(containsString("<span class=\"count\">1 열림</span>")));
        mvc.perform(as(get("/products/" + product.getId()), otherBuyer)).andExpect(content().string(containsString("<span class=\"count\">1 열림</span>")));

        // 작성자는 자기 비공개 이슈를 보고 센다. 다른 구매자의 비공개 이슈는 보지 못한다.
        IssueListPage mine = page(as(get(list()), author));
        assertThat(mine.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId, bugId);
        assertThat(mine.rows().getFirst().privateIssue()).isTrue();
        assertThat(mine.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 2", "닫힘 1", "전체 3");
        assertThat(mine.product().openCount()).isEqualTo(2);
        mvc.perform(as(get("/products/" + product.getId()), author)).andExpect(content().string(containsString("<span class=\"count\">2 열림</span>")));

        // 판매자와 관리자는 모두 보고 센다.
        for (User all : List.of(seller, admin)) {
            IssueListPage everything = page(as(get(list()), all));
            assertThat(everything.rows()).extracting(IssueListPage.Row::id).containsExactly(questionId, bugId);
            assertThat(everything.states()).extracting(IssueListPage.Filter::label).containsExactly("열림 2", "닫힘 1", "전체 3");
            assertThat(everything.product().openCount()).isEqualTo(2);
            mvc.perform(as(get("/products/" + product.getId()), all)).andExpect(content().string(containsString("<span class=\"count\">2 열림</span>")));
        }

        mvc.perform(get(detail(questionId))).andExpect(status().isNotFound());
        mvc.perform(as(get(detail(questionId)), otherBuyer)).andExpect(status().isNotFound());
        for (User allowed : List.of(author, seller, admin)) {
            mvc.perform(as(get(detail(questionId)), allowed)).andExpect(status().isOk())
                    .andExpect(content().string(allOf(containsString("맥에서도 쓸 수 있나요"), containsString("#i-lock"), containsString("</svg> 비공개"))));
        }
    }

    @Test
    void wrongProductOrUnknownIssueIsNotFound() throws Exception {
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        mvc.perform(get("/products/" + other.getId() + "/issues/" + bugId)).andExpect(status().isNotFound());
        mvc.perform(get(list() + "/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/products/999999/issues")).andExpect(status().isNotFound());
        mvc.perform(get("/products/" + other.getId() + "/issues")).andExpect(status().isOk())
                .andExpect(content().string(containsString("아직 올라온 이슈가 없습니다.")));
    }

    @Test
    void reopenButtonIsOnlyForTheAuthorOnceAndRefundedAuthorsLoseTheBadge() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        assertThat(issue(as(get(detail(resolvedId)), author)).canReopen()).isTrue();
        assertThat(issue(as(get(detail(resolvedId)), otherBuyer)).canReopen()).isFalse();
        mvc.perform(as(get(detail(resolvedId)), author)).andExpect(content().string(allOf(containsString("data-reopen"),
                containsString("작성자가 한 번 다시 열 수 있어요"))));

        issueService.reopen(resolvedId, author.getId(), false);
        move(resolvedId, IssueStatus.ACKNOWLEDGED);
        move(resolvedId, IssueStatus.IN_PROGRESS);
        move(resolvedId, IssueStatus.RESOLVED);
        assertThat(issue(as(get(detail(resolvedId)), author)).canReopen()).isFalse();

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        long orderId = testIssues.pay(product, refunded);
        long refundedIssue = testIssues.open(product, refunded, IssueType.BUG, "환불 전에 남긴 이슈");
        move(refundedIssue, IssueStatus.ACKNOWLEDGED);
        move(refundedIssue, IssueStatus.IN_PROGRESS);
        move(refundedIssue, IssueStatus.RESOLVED);
        assertThat(issue(as(get(detail(refundedIssue)), refunded)).canReopen()).isTrue();
        purchases.refund(orderId, refunded.getId());
        assertThat(issue(as(get(detail(refundedIssue)), refunded)).canReopen()).isFalse();
        IssueListPage page = page(get(list()).param("state", "all"));
        assertThat(page.rows()).filteredOn(r -> r.id() == refundedIssue).extracting(IssueListPage.Row::verifiedBuyer).containsExactly(false);
        assertThat(page.rows()).filteredOn(r -> r.id() == bugId).extracting(IssueListPage.Row::verifiedBuyer).containsExactly(true);
    }

    @Test
    void pagesKeepTheConditionsInEveryLink() throws Exception {
        for (int i = 0; i < 20; i++) {
            testIssues.open(product, author, IssueType.BUG, "버그 " + i);
        }
        IssueListPage first = page(get(list()).param("type", "BUG"));
        assertThat(first.rows()).hasSize(20);
        assertThat(first.nextUrl()).isEqualTo(list() + "?type=BUG&page=2");
        assertThat(first.pages()).extracting(IssueListPage.PageLink::number).containsExactly(1, 2);

        IssueListPage second = page(get(list()).param("type", "BUG").param("page", "2"));
        assertThat(second.rows()).extracting(IssueListPage.Row::id).containsExactly(bugId);
        assertThat(second.rows().getFirst().url()).isEqualTo(list() + "/" + bugId + "?type=BUG&page=2");
        assertThat(second.previousUrl()).isEqualTo(list() + "?type=BUG");
    }
}
