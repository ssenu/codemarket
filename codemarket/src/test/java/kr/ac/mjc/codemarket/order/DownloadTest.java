package kr.ac.mjc.codemarket.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

class DownloadTest extends IntegrationTestBase {

    @Autowired
    private OrderService orderService;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private UserRepository users;
    @Autowired
    private FileStorage storage;

    private User seller;
    private User buyer;
    private Product product;
    private ProductVersion version;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        version = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
    }

    private long paidOrder(User who) {
        long id = orderService.create(who.getId(), testProducts.firstTier(product).getId());
        orderService.pay(id, who.getId(), true);
        return id;
    }

    private ResultActions download(User as, long productId, long versionId) throws Exception {
        return mvc.perform(get("/api/products/" + productId + "/versions/" + versionId + "/download").with(user(testUsers.principal(as))));
    }

    private OrderStatus statusOf(long orderId) {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    @Test
    void firstDownloadConfirmsThePurchase() throws Exception {
        long orderId = paidOrder(buyer);

        download(buyer, product.getId(), version.getId())
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/octet-stream"))
                .andExpect(content().bytes("ExcelBot Pro 1.0.0".getBytes(StandardCharsets.UTF_8)))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"ExcelBot Pro-1.0.0.zip\"; filename*=UTF-8''ExcelBot%20Pro-1.0.0.zip"));

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(orders.findById(orderId).orElseThrow().getConfirmedAt()).isEqualTo(LocalDateTime.now(clock));
    }

    @Test
    void sellerAndAdminDownloadWithoutBuying() throws Exception {
        download(seller, product.getId(), version.getId()).andExpect(status().isOk());
        download(testUsers.createAdmin("admin@example.com", "운영자"), product.getId(), version.getId()).andExpect(status().isOk());
    }

    @Test
    void adminWhoBoughtConfirmsByDownloading() throws Exception {
        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        long orderId = paidOrder(admin);

        download(admin, product.getId(), version.getId()).andExpect(status().isOk());

        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void anonymousAndNonBuyersAreRejected() throws Exception {
        mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download"))
                .andExpect(status().isUnauthorized());
        download(testUsers.create("stranger@example.com", "다른회원"), product.getId(), version.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("구매한 회원만 내려받을 수 있습니다."));
    }

    @Test
    void pendingAndRefundedOrdersDoNotCount() throws Exception {
        orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        download(buyer, product.getId(), version.getId()).andExpect(status().isForbidden());

        User refunder = testUsers.create("refund@example.com", "환불회원");
        long refunded = paidOrder(refunder);
        purchases.refund(refunded, refunder.getId());
        download(refunder, product.getId(), version.getId()).andExpect(status().isForbidden());
    }

    @Test
    void buyersKeepDownloadingAfterProductIsHiddenOrSellerLeaves() throws Exception {
        long orderId = paidOrder(buyer);
        Product hidden = products.findById(product.getId()).orElseThrow();
        hidden.hideForWithdrawal();
        products.save(hidden);
        seller.withdraw(LocalDateTime.now(clock));
        users.save(seller);

        download(buyer, product.getId(), version.getId()).andExpect(status().isOk());
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);

        download(testUsers.create("stranger@example.com", "다른회원"), product.getId(), version.getId())
                .andExpect(status().isNotFound());
    }

    @Test
    void versionMustBelongToTheProduct() throws Exception {
        paidOrder(buyer);
        Product other = testProducts.published(seller, "다른 상품", 10_000);
        long otherVersion = versions.findByProductIdOrderByIdDesc(other.getId()).getFirst().getId();

        download(buyer, product.getId(), otherVersion).andExpect(status().isNotFound());
        download(buyer, product.getId(), 999_999L).andExpect(status().isNotFound());
    }

    @Test
    void missingFileIsNotFoundAndDoesNotConfirm() throws Exception {
        long orderId = paidOrder(buyer);
        storage.delete(files.findById(version.getFile().getId()).orElseThrow().getStorageKey());

        download(buyer, product.getId(), version.getId())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
        assertThat(statusOf(orderId)).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void fileNameIsEncodedSoItCannotBreakTheHeader() throws Exception {
        byte[] content = "v2".getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(seller, "엑셀봇 \"최신\"; v2.zip", key, content.length, "application/octet-stream", false));
        ProductVersion v2 = new ProductVersion(product, "2.0.0", "새 버전", file);
        v2.approve(LocalDateTime.now(clock));
        v2 = versions.save(v2);

        download(seller, product.getId(), v2.getId())
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", allOf(
                        startsWith("attachment; filename=\""),
                        containsString("\\\"; v2.zip\""),
                        endsWith("; filename*=UTF-8''%EC%97%91%EC%85%80%EB%B4%87%20%22%EC%B5%9C%EC%8B%A0%22%3B%20v2.zip"))));
    }

    @Test
    void lineBreaksInTheFileNameNeverReachTheHeader() throws Exception {
        byte[] content = "v3".getBytes(StandardCharsets.UTF_8);
        String key = storage.save(new ByteArrayInputStream(content));
        StoredFile file = files.save(new StoredFile(seller, "a\r\nSet-Cookie: x=1.zip", key, content.length, "application/octet-stream", false));
        ProductVersion v3 = new ProductVersion(product, "3.0.0", "개행", file);
        v3.approve(LocalDateTime.now(clock));
        v3 = versions.save(v3);

        String disposition = download(seller, product.getId(), v3.getId())
                .andExpect(status().isOk())
                .andReturn().getResponse().getHeader("Content-Disposition");

        assertThat(disposition).isNotNull().doesNotContain("\r").doesNotContain("\n");
    }

    /** 다운로드와 환불이 겹치면 어느 한쪽만 이긴다. 교착이나 일반 409("다른 요청과 겹쳤습니다")로 끝나서는 안 된다. */
    @Test
    void downloadAndRefundRacingEndWithOneClearWinner() throws Exception {
        for (int i = 0; i < 10; i++) {
            User racer = testUsers.create("racer" + i + "@example.com", "경합" + i);
            long orderId = paidOrder(racer);

            List<MockHttpServletResponse> responses = Races.run(List.<Callable<MockHttpServletResponse>>of(
                    () -> download(racer, product.getId(), version.getId()).andReturn().getResponse(),
                    () -> mvc.perform(post("/api/orders/" + orderId + "/refund").with(user(testUsers.principal(racer))).with(csrf()))
                            .andReturn().getResponse()));
            MockHttpServletResponse download = responses.get(0);
            MockHttpServletResponse refund = responses.get(1);
            String downloadBody = download.getContentAsString(StandardCharsets.UTF_8);
            String refundBody = refund.getContentAsString(StandardCharsets.UTF_8);

            if (download.getStatus() == 200) {
                assertThat(refund.getStatus()).as("round %d", i).isEqualTo(409);
                assertThat(refundBody).contains("다운로드나 라이선스 키 확인 전에만 환불할 수 있습니다.");
                assertThat(statusOf(orderId)).isEqualTo(OrderStatus.CONFIRMED);
            } else {
                assertThat(refund.getStatus()).as("round %d", i).isEqualTo(200);
                assertThat(download.getStatus()).isEqualTo(403);
                assertThat(downloadBody).contains("구매한 회원만 내려받을 수 있습니다.");
                assertThat(statusOf(orderId)).isEqualTo(OrderStatus.REFUNDED);
            }
            assertThat(downloadBody + refundBody).doesNotContain("다른 요청과 겹쳤습니다");
        }
    }
}
