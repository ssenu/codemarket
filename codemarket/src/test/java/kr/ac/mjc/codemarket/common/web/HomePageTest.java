package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class HomePageTest extends IntegrationTestBase {

    @Autowired
    private OrderRepository orders;
    @Autowired
    private UserRepository users;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private TransactionTemplate tx;

    private Map<String, Object> model() throws Exception {
        return mvc.perform(get("/home")).andExpect(status().isOk()).andReturn().getModelAndView().getModel();
    }

    @SuppressWarnings("unchecked")
    private List<String> popularTitles() throws Exception {
        return ((List<ProductCard>) model().get("popularProducts")).stream().map(ProductCard::title).toList();
    }

    @SuppressWarnings("unchecked")
    private List<String> sellerNames() throws Exception {
        return ((List<SellerCard>) model().get("popularSellers")).stream().map(SellerCard::nickname).toList();
    }

    private void paidOrder(User buyer, Product product) {
        tx.executeWithoutResult(status -> {
            Order order = new Order(users.getReferenceById(buyer.getId()), testProducts.firstTier(product));
            order.pay(new BigDecimal("0.15"), LocalDateTime.now(clock));
            orders.save(order);
        });
    }

    @Test
    void thisWeeksSalesComeBeforeOldSales() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        User buyer = testUsers.create("buyer@example.com", "김민준");
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "예전에 많이 팔림", 10_000, p -> {
            for (int i = 0; i < 50; i++) {
                p.increaseSales();
            }
        });
        Product recent = testProducts.published(seller, "이번 주에 팔림", 10_000);
        Product old = testProducts.published(seller, "지난달에 팔림", 10_000);
        paidOrder(buyer, old);
        clock.advance(Duration.ofDays(30));
        paidOrder(buyer, recent);
        for (int i = 0; i < 3; i++) {
            testProducts.published(seller, "기타 " + i, 10_000);
        }

        List<String> titles = popularTitles();
        assertThat(titles).hasSize(4);
        assertThat(titles.subList(0, 2)).containsExactly("이번 주에 팔림", "예전에 많이 팔림");
    }

    @Test
    void onlyActiveSellersTakingOutsourcingAreShown() throws Exception {
        User busy = testUsers.createSeller("busy@example.com", "많이판판매자");
        testProducts.published(busy, ProductType.SOURCE, ProductCategory.AUTOMATION, "인기 상품", 10_000, p -> {
            p.increaseSales();
            p.updateRating(new BigDecimal("4.8"), 10);
        });
        testUsers.createSeller("new@example.com", "새판매자");
        User paused = testUsers.createSeller("paused@example.com", "쉬는판매자");
        sellers.findByUserId(paused.getId()).ifPresent(profile -> {
            profile.stopOutsourcing();
            sellers.save(profile);
        });
        User gone = testUsers.createSeller("gone@example.com", "떠난판매자");
        gone.withdraw(LocalDateTime.now(clock));
        users.save(gone);

        assertThat(sellerNames()).containsExactly("많이판판매자", "새판매자");
        @SuppressWarnings("unchecked")
        SellerCard first = ((List<SellerCard>) model().get("popularSellers")).getFirst();
        assertThat(first.ratingAvg()).isEqualByComparingTo("4.8");
        assertThat(first.productCount()).isEqualTo(1);
        assertThat(first.initial()).isEqualTo("많");
    }

    @Test
    void homeLinksToMarketCategoriesAndCreators() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "박지훈");
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);

        mvc.perform(get("/home"))
                .andExpect(content().string(allOf(
                        containsString("action=\"/market\""),
                        containsString("href=\"/market?category=AUTOMATION\""),
                        containsString("업무 자동화"),
                        containsString("href=\"/products/" + product.getId() + "\""),
                        containsString("href=\"/creators/" + seller.getId() + "\""),
                        containsString("href=\"/creators\""))));
    }

    @Test
    void emptySiteShowsFriendlyMessages() throws Exception {
        mvc.perform(get("/home"))
                .andExpect(content().string(allOf(
                        containsString("아직 공개된 상품이 없습니다."),
                        containsString("외주를 받는 제작자가 아직 없습니다."))));
    }
}
