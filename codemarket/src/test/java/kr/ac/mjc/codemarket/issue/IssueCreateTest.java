package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

/** 이슈는 결제했고 환불하지 않은 구매자만 남긴다. 발생 버전은 구매자에게 열린 버전만 고른다(스펙 7.3, 2단계 Task 10). */
class IssueCreateTest extends IntegrationTestBase {

    @Autowired
    private IssueRepository issues;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private JdbcTemplate jdbc;

    private User seller;
    private User buyer;
    private Product product;
    private ProductVersion v1;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private Map<String, Object> bug(Long versionId) {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "BUG");
        body.put("title", "  암호가 걸린 파일에서 멈춥니다  ");
        body.put("body", "**재현 방법**\n1. 암호 파일 열기");
        body.put("environment", " Windows 11 ");
        body.put("affectedVersionId", versionId);
        return body;
    }

    private MockHttpServletRequestBuilder request(Map<String, Object> body) {
        return post("/api/products/" + product.getId() + "/issues").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    private ResultActions create(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(request(body).with(user(testUsers.principal(as))));
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.id")).longValue();
    }

    /** 이슈 알림의 "받는 사람 id 종류 링크" 줄. 구매할 때 판매자에게 가는 주문 알림은 뺀다. */
    private List<String> notifications() {
        return jdbc.queryForList("select concat(user_id, ' ', type, ' ', link) from notification where type like 'ISSUE%' order by id", String.class);
    }

    @Test
    void buyerOpensIssueAndSellerIsNotified() throws Exception {
        long id = id(create(buyer, bug(v1.getId())).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true)));

        Issue issue = issues.findById(id).orElseThrow();
        assertThat(issue.getTitle()).isEqualTo("암호가 걸린 파일에서 멈춥니다");
        assertThat(issue.getBody()).isEqualTo("**재현 방법**\n1. 암호 파일 열기");
        assertThat(issue.getEnvironment()).isEqualTo("Windows 11");
        assertThat(issue.getType()).isEqualTo(IssueType.BUG);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.isPrivateIssue()).isFalse();
        assertThat(jdbc.queryForObject("select affected_version_id from issue where id = ?", Long.class, id)).isEqualTo(v1.getId());
        assertThat(jdbc.queryForObject("select author_id from issue where id = ?", Long.class, id)).isEqualTo(buyer.getId());
        assertThat(notifications()).containsExactly(seller.getId() + " ISSUE_OPENED /products/" + product.getId() + "/issues/" + id);
    }

    @Test
    void versionIsOptionalAndBlankEnvironmentIsStoredAsNull() throws Exception {
        Map<String, Object> body = bug(null);
        body.put("environment", "   ");
        long id = id(create(buyer, body).andExpect(status().isOk()));

        assertThat(jdbc.queryForObject("select affected_version_id from issue where id = ?", Long.class, id)).isNull();
        assertThat(issues.findById(id).orElseThrow().getEnvironment()).isNull();
    }

    @Test
    void onlyBuyersWhoKeptTheirPurchaseCanOpenIssues() throws Exception {
        mvc.perform(request(bug(null))).andExpect(status().isUnauthorized());
        create(testUsers.create("stranger@example.com", "구경꾼"), bug(null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 상품을 구매한 회원만 이슈를 남길 수 있습니다."));
        create(seller, bug(null)).andExpect(status().isForbidden());
        create(testUsers.createAdmin("admin@example.com", "운영자"), bug(null)).andExpect(status().isForbidden());

        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        create(refunded, bug(null)).andExpect(status().isForbidden());

        assertThat(issues.count()).isZero();
        assertThat(notifications()).isEmpty();
    }

    @Test
    void pendingOrOtherProductsVersionCannotBeChosen() throws Exception {
        ProductVersion pending = testProducts.pendingVersion(product, "2.0.0");
        assertThat(pending.isApproved()).isFalse();
        create(buyer, bug(pending.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("발생 버전을 다시 골라 주세요."));

        Product other = testProducts.published(seller, "다른 상품", 10_000);
        ProductVersion otherVersion = versions.findByProductIdOrderByIdDesc(other.getId()).getFirst();
        create(buyer, bug(otherVersion.getId())).andExpect(status().isBadRequest());
        create(buyer, bug(999_999L)).andExpect(status().isBadRequest());

        assertThat(issues.count()).isZero();
    }

    @Test
    void buyerKeepsReportingWhileProductIsUnderReviewButOthersSeeNothing() throws Exception {
        testProducts.pendingVersion(product, "2.0.0");
        assertThat(products.findById(product.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.IN_REVIEW);

        create(buyer, bug(v1.getId())).andExpect(status().isOk());
        create(testUsers.create("stranger@example.com", "구경꾼"), bug(null))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("상품을 찾을 수 없습니다."));
        mvc.perform(post("/api/products/999999/issues").with(csrf()).with(user(testUsers.principal(buyer)))
                .contentType(MediaType.APPLICATION_JSON).content(json(bug(null)))).andExpect(status().isNotFound());
    }

    @Test
    void requestIsValidated() throws Exception {
        Map<String, Object> blankTitle = bug(null);
        blankTitle.put("title", "   ");
        create(buyer, blankTitle).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("제목을 입력해 주세요."));

        Map<String, Object> noType = bug(null);
        noType.remove("type");
        create(buyer, noType).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("유형을 골라 주세요."));

        Map<String, Object> unknownType = bug(null);
        unknownType.put("type", "PRAISE");
        create(buyer, unknownType).andExpect(status().isBadRequest());

        Map<String, Object> longBody = bug(null);
        longBody.put("body", "가".repeat(10_001));
        create(buyer, longBody).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("내용은 10,000자까지 쓸 수 있습니다."));

        Map<String, Object> longTitle = bug(null);
        longTitle.put("title", "가".repeat(101));
        create(buyer, longTitle).andExpect(status().isBadRequest());

        assertThat(issues.count()).isZero();
    }
}
