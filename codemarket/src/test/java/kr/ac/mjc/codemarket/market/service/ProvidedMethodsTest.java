package kr.ac.mjc.codemarket.market.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 팀원이 호출하는 메서드가 약속대로 동작하는지 확인한다. */
class ProvidedMethodsTest extends IntegrationTestBase {

    @Autowired
    private ProductService productService;
    @Autowired
    private OrderQueryService orderQueries;
    @Autowired
    private NotificationService notifications;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderRepository orders;

    private User seller;
    private User buyer;
    private Product product;
    private LicenseTier tier;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "판매자");
        buyer = testUsers.create("buyer@example.com", "구매자");
        Product draft = new Product(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "ExcelBot Pro", "요약", "설명");
        draft.submit(false, LocalDateTime.now(clock));
        product = products.save(draft);
        tier = tiers.save(new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
    }

    private Product reload() {
        return products.findById(product.getId()).orElseThrow();
    }

    @Test
    void approvePublishesAndNotifiesSeller() {
        productService.approve(product.getId());
        assertThat(reload().getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void rejectStoresReasonAndNotifiesSeller() {
        productService.reject(product.getId(), "설명이 부족합니다.");
        assertThat(reload().getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(reload().getRejectReason()).isEqualTo("설명이 부족합니다.");
        assertThat(notifications.unreadCount(seller.getId())).isEqualTo(1);
    }

    @Test
    void unknownProductIsNotFound() {
        assertThatThrownBy(() -> productService.approve(999L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void updateRatingRoundsToOneDecimal() {
        productService.updateRating(product.getId(), new BigDecimal("4.567").setScale(3, RoundingMode.HALF_UP), 3);
        assertThat(reload().getRatingAvg()).isEqualByComparingTo("4.6");
        assertThat(reload().getRatingCount()).isEqualTo(3);
    }

    @Test
    void hasPurchasedIsTrueOnlyForPaidOrConfirmed() {
        LocalDateTime now = LocalDateTime.now(clock);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        product.approve(now);
        products.save(product);

        Order order = orders.save(new Order(buyer, tier));
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();

        order.pay(new BigDecimal("0.15"), now);
        order = orders.save(order);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isTrue();

        order.refund(now);
        orders.save(order);
        assertThat(orderQueries.hasPurchased(buyer.getId(), product.getId())).isFalse();
    }
}
