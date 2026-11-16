package kr.ac.mjc.codemarket.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.admin.dto.AdminSummary;
import kr.ac.mjc.codemarket.admin.dto.MemberPage;
import kr.ac.mjc.codemarket.admin.dto.MemberRow;
import kr.ac.mjc.codemarket.admin.dto.ReviewItem;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

class AdminTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;
    @Autowired
    private UserRepository users;

    private User admin;
    private User seller;

    @BeforeEach
    void setUp() {
        admin = testUsers.createAdmin("admin@example.com", "관리자");
        seller = testUsers.createSeller("seller@example.com", "판매자");
    }

    /** 판매자가 처음 심사를 요청한 상품(IN_REVIEW, 공개된 적 없음). */
    private Product inReview(String title) {
        Product product = new Product(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, title, title + " 요약", title + " 소개");
        product.updateMinPrice(10_000);
        product.submit(false, LocalDateTime.now(clock));
        return products.save(product);
    }

    private ProductStatus statusOf(Product product) {
        return products.findById(product.getId()).orElseThrow().getStatus();
    }

    private Map<String, Object> adminPage(String query) throws Exception {
        MvcResult result = mvc.perform(get("/admin" + query).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk()).andReturn();
        return result.getModelAndView().getModel();
    }

    // ---- 상품 심사 ----

    @Test
    void approveMakesProductPublished() throws Exception {
        Product product = inReview("POS 프로그램");

        mvc.perform(post("/api/admin/products/{id}/approve", product.getId())
                        .with(user(testUsers.principal(admin))).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(statusOf(product)).isEqualTo(ProductStatus.PUBLISHED);
    }

    @Test
    void rejectWithReasonMakesProductRejected() throws Exception {
        Product product = inReview("POS 프로그램");

        mvc.perform(post("/api/admin/products/{id}/reject", product.getId())
                        .with(user(testUsers.principal(admin))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "스크린샷이 부족합니다."))))
                .andExpect(status().isOk());

        Product saved = products.findById(product.getId()).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(saved.getRejectReason()).isEqualTo("스크린샷이 부족합니다.");
    }

    @Test
    void rejectWithBlankReasonIs400() throws Exception {
        Product product = inReview("POS 프로그램");

        mvc.perform(post("/api/admin/products/{id}/reject", product.getId())
                        .with(user(testUsers.principal(admin))).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        assertThat(statusOf(product)).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void approvingPublishedProductIs409() throws Exception {
        Product product = testProducts.published(seller, "이미 공개", 10_000);

        mvc.perform(post("/api/admin/products/{id}/approve", product.getId())
                        .with(user(testUsers.principal(admin))).with(csrf()))
                .andExpect(status().isConflict());
    }

    // ---- 권한 ----

    @Test
    void normalUserGets403OnAdminPage() throws Exception {
        User member = testUsers.create("member@example.com", "회원");

        mvc.perform(get("/admin").with(user(testUsers.principal(member))))
                .andExpect(status().isForbidden());
    }

    @Test
    void normalUserGets403OnApproveApi() throws Exception {
        User member = testUsers.create("member@example.com", "회원");
        Product product = inReview("POS 프로그램");

        mvc.perform(post("/api/admin/products/{id}/approve", product.getId())
                        .with(user(testUsers.principal(member))).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(statusOf(product)).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void guestCannotOpenAdminPage() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection());
    }

    // ---- 화면 ----

    @Test
    void summaryCountsPendingMembersAndThisWeeksPaidOrders() throws Exception {
        inReview("심사 대기 1");
        inReview("심사 대기 2");
        Product product = testProducts.published(seller, "공개 상품", 10_000);
        // 시계는 2026-11-16(월) 10:00이다. 지난 토요일 결제는 이번 주가 아니다.
        clock.advance(Duration.ofDays(-2));
        testIssues.buyer(product, "old@example.com", "지난주 구매자");
        clock.advance(Duration.ofDays(2));
        testIssues.buyer(product, "new@example.com", "이번주 구매자");

        AdminSummary summary = (AdminSummary) adminPage("").get("summary");

        // 관리자, 판매자, 구매자 2명
        assertThat(summary).isEqualTo(new AdminSummary(2, 4, 1));
    }

    @Test
    @SuppressWarnings("unchecked")
    void reviewQueueShowsOnlyInReviewProductsOldestFirst() throws Exception {
        Product first = inReview("먼저 요청");
        clock.advance(Duration.ofHours(3));
        Product second = inReview("나중 요청");
        testProducts.published(seller, "공개 상품", 10_000);

        List<ReviewItem> queue = (List<ReviewItem>) adminPage("").get("reviews");

        assertThat(queue).extracting(ReviewItem::productId).containsExactly(first.getId(), second.getId());
        assertThat(queue.getFirst().sellerNickname()).isEqualTo("판매자");
        assertThat(queue.getFirst().executable()).isTrue();
        assertThat(queue.getFirst().resubmission()).isFalse();
        assertThat(queue.getFirst().waiting()).isEqualTo("3시간");
    }

    @Test
    void memberListMasksEmails() throws Exception {
        testUsers.create("buyer@example.com", "구매자");

        MvcResult result = mvc.perform(get("/admin").with(user(testUsers.principal(admin))))
                .andExpect(status().isOk()).andReturn();
        String html = result.getResponse().getContentAsString();
        MemberPage members = (MemberPage) result.getModelAndView().getModel().get("members");

        assertThat(members.rows()).extracting(MemberRow::maskedEmail)
                .contains("b***@example.com", "a***@example.com", "s***@example.com");
        assertThat(html).contains("b***@example.com")
                .doesNotContain("buyer@example.com", "seller@example.com", "admin@example.com");
    }

    @Test
    void withdrawnMemberHasBlankEmail() throws Exception {
        User gone = testUsers.create("gone@example.com", "떠난 회원");
        gone.withdraw(LocalDateTime.now(clock));
        users.save(gone);

        MemberPage members = (MemberPage) adminPage("").get("members");

        MemberRow row = members.rows().stream().filter(r -> r.id() == gone.getId()).findFirst().orElseThrow();
        assertThat(row.maskedEmail()).isEmpty();
        assertThat(row.active()).isFalse();
    }

    @Test
    void memberListIsPagedBy20() throws Exception {
        for (int i = 0; i < 21; i++) {
            testUsers.create("m" + i + "@example.com", "회원" + i);
        }

        MemberPage first = (MemberPage) adminPage("").get("members");
        MemberPage second = (MemberPage) adminPage("?page=2").get("members");

        assertThat(first.total()).isEqualTo(23);
        assertThat(first.rows()).hasSize(20);
        assertThat(first.nextUrl()).isEqualTo("/admin?page=2#members");
        assertThat(second.rows()).hasSize(3);
        assertThat(second.nextUrl()).isNull();
    }
}
