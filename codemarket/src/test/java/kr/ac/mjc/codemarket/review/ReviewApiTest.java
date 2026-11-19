package kr.ac.mjc.codemarket.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 리뷰는 결제한 구매자가 상품마다 하나씩 쓰고, 판매자는 답글을 하나 단다(스펙 7.11). */
class ReviewApiTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;

    private User seller;
    private User buyer;
    private Product product;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        buyer = testIssues.buyer(product, "buyer@example.com", "김민준");
    }

    private MockHttpServletRequestBuilder write(int rating, String body) {
        return post("/api/products/" + product.getId() + "/reviews").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("rating", rating, "body", body)));
    }

    private ResultActions as(User user, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(user(testUsers.principal(user))));
    }

    private long reviewId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.id")).longValue();
    }

    private Product reload() {
        return products.findById(product.getId()).orElseThrow();
    }

    @Test
    void buyerWritesReviewAndProductRatingIsUpdated() throws Exception {
        as(buyer, write(4, "  잘 됩니다  ")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(4))
                .andExpect(jsonPath("$.data.body").value("잘 됩니다"))
                .andExpect(jsonPath("$.data.authorName").value("김**"))
                .andExpect(jsonPath("$.data.verified").value(true));

        User second = testIssues.buyer(product, "second@example.com", "이서연");
        as(second, write(5, "최고예요")).andExpect(status().isOk());

        assertThat(reload().getRatingCount()).isEqualTo(2);
        assertThat(reload().getRatingAvg()).isEqualByComparingTo(new BigDecimal("4.5"));

        // 조회는 비회원도 한다.
        mvc.perform(get("/api/products/" + product.getId() + "/reviews")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2))
                .andExpect(jsonPath("$.data.average").value(4.5))
                .andExpect(jsonPath("$.data.distribution[0]").value(1))
                .andExpect(jsonPath("$.data.distribution[1]").value(1))
                .andExpect(jsonPath("$.data.canWrite").value(false));
        mvc.perform(get("/api/sellers/" + seller.getId() + "/reviews")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(2))
                .andExpect(jsonPath("$.data.reviews[0].productTitle").value("ExcelBot Pro"));
    }

    @Test
    void onlyBuyersCanWriteOncePerProduct() throws Exception {
        User stranger = testUsers.create("stranger@example.com", "구경꾼");

        mvc.perform(write(5, "비회원")).andExpect(status().isUnauthorized());
        as(stranger, write(5, "안 샀어요")).andExpect(status().isForbidden());
        as(seller, write(5, "내 상품 최고")).andExpect(status().isForbidden());

        as(buyer, write(5, "첫 리뷰")).andExpect(status().isOk());
        as(buyer, write(1, "두 번째")).andExpect(status().isConflict());

        as(buyer, write(0, "별점 없음")).andExpect(status().isBadRequest());
        assertThat(reload().getRatingCount()).isEqualTo(1);
    }

    @Test
    void onlyAuthorEditsOrDeletes() throws Exception {
        long id = reviewId(as(buyer, write(2, "아쉬워요")).andExpect(status().isOk()));
        User other = testIssues.buyer(product, "other@example.com", "최하은");
        MockHttpServletRequestBuilder edit = patch("/api/reviews/" + id).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("rating", 5, "body", "고쳐 썼어요")));

        as(other, edit).andExpect(status().isForbidden());
        as(other, delete("/api/reviews/" + id).with(csrf())).andExpect(status().isForbidden());

        as(buyer, edit).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rating").value(5))
                .andExpect(jsonPath("$.data.edited").value(true));
        assertThat(reload().getRatingAvg()).isEqualByComparingTo(new BigDecimal("5.0"));

        as(buyer, delete("/api/reviews/" + id).with(csrf())).andExpect(status().isOk());
        assertThat(reload().getRatingCount()).isZero();
        assertThat(reload().getRatingAvg()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void onlyProductSellerRepliesOnce() throws Exception {
        long id = reviewId(as(buyer, write(5, "좋아요")).andExpect(status().isOk()));
        User otherSeller = testUsers.createSeller("other-seller@example.com", "이서연");
        MockHttpServletRequestBuilder reply = post("/api/reviews/" + id + "/reply").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "감사합니다!")));

        as(buyer, reply).andExpect(status().isForbidden());
        as(otherSeller, reply).andExpect(status().isForbidden());

        as(seller, reply).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sellerReply").value("감사합니다!"))
                .andExpect(jsonPath("$.data.sellerName").value("박지훈"));
        as(seller, reply).andExpect(status().isConflict());
    }

    @Test
    void unknownProductIsNotFound() throws Exception {
        mvc.perform(get("/api/products/999999/reviews")).andExpect(status().isNotFound());
    }
}
