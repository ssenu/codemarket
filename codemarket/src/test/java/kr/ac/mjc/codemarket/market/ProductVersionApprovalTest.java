package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.TierRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import kr.ac.mjc.codemarket.order.dto.PurchaseView;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

/** 새 버전은 상품이 승인될 때까지 기존 구매자에게 열리지 않고, 다른 사이트에서 연 다운로드는 거절된다. */
class ProductVersionApprovalTest extends IntegrationTestBase {

    @Autowired
    private SellerProductService sellerProducts;
    @Autowired
    private ProductService productService;
    @Autowired
    private MarketQueryService market;
    @Autowired
    private MyPurchaseService purchases;
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ProductRepository products;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private FileStorage storage;

    private User seller;
    private User buyer;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long orderId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        buyer = testUsers.create("buyer@example.com", "김민준");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        orderId = orderService.create(buyer.getId(), testProducts.firstTier(product).getId());
        orderService.pay(orderId, buyer.getId(), true);
    }

    /** 판매자가 새 버전을 올린다. 자동 승인이 꺼져 있어 공개 상품은 재심사로 돌아간다. */
    private ProductVersion uploadVersion(String version) {
        byte[] content = ("ExcelBot Pro " + version).getBytes(StandardCharsets.UTF_8);
        StoredFile file = files.save(new StoredFile(seller, "ExcelBot-" + version + ".zip", storage.save(new ByteArrayInputStream(content)),
                content.length, "application/octet-stream", false));
        long id = sellerProducts.addVersion(product.getId(), seller.getId(), new VersionRequest(version, version + " 변경 내용", file.getId())).id();
        return versions.findById(id).orElseThrow();
    }

    private ResultActions download(User as, ProductVersion version) throws Exception {
        return mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download")
                .with(user(testUsers.principal(as))));
    }

    private ResultActions downloadFrom(String site, ProductVersion version) throws Exception {
        return mvc.perform(get("/api/products/" + product.getId() + "/versions/" + version.getId() + "/download")
                .with(user(testUsers.principal(buyer))).header("Sec-Fetch-Site", site));
    }

    private ProductStatus statusOf() {
        return products.findById(product.getId()).orElseThrow().getStatus();
    }

    private OrderStatus orderStatus() {
        return orders.findById(orderId).orElseThrow().getStatus();
    }

    private boolean approved(ProductVersion version) {
        return versions.findById(version.getId()).orElseThrow().isApproved();
    }

    private PurchaseView purchase() {
        return purchases.purchases(buyer.getId()).getFirst();
    }

    private String cardMeta() {
        return market.cards(List.of(product)).getFirst().meta();
    }

    @Test
    void buyerCannotGetPendingVersionButKeepsLastApproved() throws Exception {
        ProductVersion v2 = uploadVersion("2.0.0");

        assertThat(statusOf()).isEqualTo(ProductStatus.IN_REVIEW);
        assertThat(approved(v2)).isFalse();

        download(buyer, v2).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        assertThat(purchase().downloadVersion()).isEqualTo("1.0.0");
        assertThat(purchase().downloadVersionId()).isEqualTo(v1.getId());
        assertThat(cardMeta()).contains("v1.0.0").doesNotContain("2.0.0");

        download(seller, v2).andExpect(status().isOk());
        download(admin, v2).andExpect(status().isOk());
        download(buyer, v1).andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void adminApprovalOpensPendingVersionToBuyers() throws Exception {
        ProductVersion v2 = uploadVersion("2.0.0");

        productService.approve(product.getId());

        assertThat(statusOf()).isEqualTo(ProductStatus.PUBLISHED);
        ProductVersion approvedVersion = versions.findById(v2.getId()).orElseThrow();
        assertThat(approvedVersion.getApprovedAt()).isEqualTo(LocalDateTime.now(clock));
        download(buyer, v2).andExpect(status().isOk());
        assertThat(cardMeta()).contains("v2.0.0");
        assertThat(purchase().downloadVersion()).isEqualTo("2.0.0");
    }

    @Test
    void versionStaysPendingThroughRejectionUntilApproved() throws Exception {
        ProductVersion v2 = uploadVersion("2.0.0");
        productService.reject(product.getId(), "파일을 다시 확인해 주세요.");

        assertThat(approved(v2)).isFalse();
        download(buyer, v2).andExpect(status().isNotFound());

        long shot = testProducts.image(seller).getId();
        sellerProducts.update(product.getId(), seller.getId(), new ProductRequest(ProductType.SOURCE, ProductCategory.AUTOMATION, "ExcelBot Pro",
                "요약", "설명", null, List.of(shot), List.of("Windows"), List.of("Python"),
                List.of(new TierRequest(LicenseTierType.PERSONAL, 29_000L, null))));
        sellerProducts.submit(product.getId(), seller.getId());
        assertThat(statusOf()).isEqualTo(ProductStatus.IN_REVIEW);
        assertThat(approved(v2)).isFalse();
        download(buyer, v2).andExpect(status().isNotFound());

        productService.approve(product.getId());

        assertThat(approved(v2)).isTrue();
        download(buyer, v2).andExpect(status().isOk());
    }

    @Test
    void downloadFromAnotherSiteIsRefusedBeforeConfirming() throws Exception {
        downloadFrom("cross-site", v1).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        downloadFrom("same-site", v1).andExpect(status().isForbidden());
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        downloadFrom("same-origin", v1).andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void subresourceRequestsFromThisSiteDoNotConfirmThePurchase() throws Exception {
        String url = "/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download";
        mvc.perform(get(url).with(user(testUsers.principal(buyer)))
                        .header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "no-cors").header("Sec-Fetch-Dest", "image"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID);

        mvc.perform(get(url).with(user(testUsers.principal(buyer)))
                        .header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "navigate").header("Sec-Fetch-Dest", "document"))
                .andExpect(status().isOk());
        assertThat(orderStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void crossSiteIsRefusedWithSiteMessageEvenForNonBuyerOrMissingVersion() throws Exception {
        User stranger = testUsers.create("stranger@example.com", "낯선이");
        mvc.perform(get("/api/products/" + product.getId() + "/versions/" + v1.getId() + "/download")
                        .with(user(testUsers.principal(stranger))).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
        mvc.perform(get("/api/products/" + product.getId() + "/versions/999999999/download")
                        .with(user(testUsers.principal(buyer))).header("Sec-Fetch-Site", "cross-site"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 사이트 안에서 내려받아 주세요."));
    }

    @Test
    void sellerAndAdminGetDownloadLinkForPendingVersionButVisitorsDoNot() throws Exception {
        ProductVersion v2 = uploadVersion("2.0.0");
        String href = "/api/products/" + product.getId() + "/versions/" + v2.getId() + "/download";
        String path = "/products/" + product.getId();

        mvc.perform(get(path).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk()).andExpect(content().string(containsString(href)));
        mvc.perform(get(path).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk()).andExpect(content().string(containsString(href)));

        productService.approve(product.getId());
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(not(containsString("/download"))));
        mvc.perform(get(path).with(user(testUsers.principal(buyer))))
                .andExpect(status().isOk()).andExpect(content().string(not(containsString("/download"))));
    }

    @Test
    void downloadWithNoneOrNoHeaderProceeds() throws Exception {
        downloadFrom("none", v1).andExpect(status().isOk());
        download(buyer, v1).andExpect(status().isOk());
    }

    @Test
    void sellerAndAdminSeePendingVersionOnDetailAndFormButVisitorsDoNot() throws Exception {
        uploadVersion("2.0.0");
        String path = "/products/" + product.getId();

        mvc.perform(get(path).with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")))
                .andExpect(content().string(containsString("v2.0.0")));
        mvc.perform(get(path).with(user(testUsers.principal(admin))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")));
        mvc.perform(get("/seller/products/" + product.getId() + "/edit").with(user(testUsers.principal(seller))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("심사 대기")));

        // 재심사 중인 상품은 일반 방문자에게 404이고, 승인되면 방문자에게도 새 버전이 보인다.
        mvc.perform(get(path)).andExpect(status().isNotFound());
        productService.approve(product.getId());
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("v2.0.0")))
                .andExpect(content().string(not(containsString("심사 대기"))));
    }
}
