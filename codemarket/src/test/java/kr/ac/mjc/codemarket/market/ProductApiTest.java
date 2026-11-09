package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.service.ProductService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

class ProductApiTest extends IntegrationTestBase {

    @Autowired
    private StoredFileRepository files;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductService productService;
    @Autowired
    private TransactionTemplate tx;

    private User seller;
    private StoredFile shot1;
    private StoredFile shot2;
    private StoredFile productFile;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "판매자");
        shot1 = image(seller);
        shot2 = image(seller);
        productFile = privateFile(seller);
    }

    private StoredFile image(User owner) {
        return files.save(new StoredFile(owner, "shot.png", UUID.randomUUID().toString(), 10, "image/png", true));
    }

    private StoredFile privateFile(User owner) {
        return files.save(new StoredFile(owner, "app.zip", UUID.randomUUID().toString(), 10, "application/octet-stream", false));
    }

    private static Map<String, Object> tier(String type, long price, Integer deviceLimit) {
        Map<String, Object> tier = new HashMap<>();
        tier.put("tier", type);
        tier.put("price", price);
        tier.put("deviceLimit", deviceLimit);
        return tier;
    }

    private Map<String, Object> sourceRequest() {
        Map<String, Object> body = new HashMap<>();
        body.put("type", "SOURCE");
        body.put("category", "WEB_TEMPLATE");
        body.put("title", "  Flask 관리자 템플릿  ");
        body.put("summary", "로그인과 권한이 갖춰진 템플릿");
        body.put("description", "## 주요 기능\n- 로그인");
        body.put("demoUrl", "https://example.com/demo");
        body.put("screenshotFileIds", List.of(shot2.getId(), shot1.getId()));
        body.put("operatingSystems", List.of("Linux", "Web"));
        body.put("techStack", List.of("Python", " Flask ", "Python", " "));
        body.put("tiers", List.of(tier("PERSONAL", 39_000, null), tier("COMMERCIAL", 99_000, null)));
        return body;
    }

    private ResultActions send(MockHttpServletRequestBuilder request, UserPrincipal as, Object body) throws Exception {
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json(body));
        }
        return mvc.perform(request.with(user(as)).with(csrf()));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, User as, Object body) throws Exception {
        return send(request, testUsers.principal(as), body);
    }

    private long create(Map<String, Object> body) throws Exception {
        String response = send(post("/api/products"), seller, body).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.data.id")).longValue();
    }

    private void addVersion(long productId, String version) throws Exception {
        send(post("/api/products/" + productId + "/versions"), seller,
                Map.of("version", version, "changelog", "첫 버전", "fileId", productFile.getId())).andExpect(status().isOk());
    }

    private long publishedProduct() throws Exception {
        long id = create(sourceRequest());
        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());
        productService.approve(id);
        return id;
    }

    private ProductStatus statusOf(long id) {
        return products.findById(id).orElseThrow().getStatus();
    }

    @Test
    void anonymousIsRejected() throws Exception {
        mvc.perform(post("/api/products").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(sourceRequest())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void buyerCannotCreateProduct() throws Exception {
        User buyer = testUsers.create("buyer@example.com", "구매자");
        send(post("/api/products"), buyer, sourceRequest())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("판매자로 등록한 뒤 상품을 올릴 수 있습니다."));
    }

    @Test
    void sellerCreatesDraftWithTiersAndMinimumPrice() throws Exception {
        long id = create(sourceRequest());

        tx.executeWithoutResult(s -> {
            Product product = products.findById(id).orElseThrow();
            assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);
            assertThat(product.getType()).isEqualTo(ProductType.SOURCE);
            assertThat(product.getTitle()).isEqualTo("Flask 관리자 템플릿");
            assertThat(product.getMinPrice()).isEqualTo(39_000);
            assertThat(product.getDemoUrl()).isEqualTo("https://example.com/demo");
            assertThat(product.getScreenshotFileIds()).containsExactly(shot2.getId(), shot1.getId());
            assertThat(product.getOperatingSystems()).containsExactly("Linux", "Web");
            assertThat(product.getTechStack()).containsExactly("Python", "Flask");
            assertThat(product.isOwnedBy(seller.getId())).isTrue();
        });
        assertThat(tiers.findByProductId(id)).extracting(LicenseTier::getTier, LicenseTier::isActive)
                .containsExactlyInAnyOrder(
                        tuple(LicenseTierType.PERSONAL, true),
                        tuple(LicenseTierType.COMMERCIAL, true));
    }

    @Test
    void freeTierIsAllowedAndMakesTheProductFree() throws Exception {
        Map<String, Object> body = sourceRequest();
        body.put("tiers", List.of(tier("PERSONAL", 0, null), tier("COMMERCIAL", 99_000, null)));
        long id = create(body);

        assertThat(products.findById(id).orElseThrow().getMinPrice()).isZero();
        assertThat(tiers.findByProductId(id)).extracting(LicenseTier::getPrice).containsExactlyInAnyOrder(0L, 99_000L);
    }

    @Test
    void sellerRoleIsCheckedInDatabaseNotInSession() throws Exception {
        User late = testUsers.create("late@example.com", "늦은판매자");
        UserPrincipal sessionBeforeRegistration = testUsers.principal(late);
        sellers.save(new SellerProfile(late, SellerType.INDIVIDUAL, "소개", "자세한 소개"));

        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of(image(late).getId()));
        send(post("/api/products"), sessionBeforeRegistration, body).andExpect(status().isOk());
    }

    @Test
    void tierRulesFollowProductType() throws Exception {
        Map<String, Object> executable = sourceRequest();
        executable.put("type", "EXECUTABLE");
        executable.put("tiers", List.of(tier("PERSONAL", 29_000, null)));
        send(post("/api/products"), seller, executable).andExpect(status().isBadRequest());

        executable.put("tiers", List.of(tier("KEY", 29_000, 1), tier("KEY", 59_000, 3), tier("KEY", 99_000, null)));
        send(post("/api/products"), seller, executable).andExpect(status().isOk());

        Map<String, Object> body = sourceRequest();
        body.put("tiers", List.of(tier("KEY", 29_000, 1)));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("tiers", List.of(tier("PERSONAL", 29_000, 3)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("개인용·상업용·확장 라이선스에는 기기 수를 정하지 않습니다."));

        body.put("tiers", List.of(tier("PERSONAL", 29_000, null), tier("PERSONAL", 39_000, null)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("같은 라이선스가 두 번 들어 있습니다."));

        body.put("tiers", List.of(tier("PERSONAL", 999, null)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가격은 0원(무료)이거나 1,000원 이상이어야 합니다."));

        body.put("tiers", List.of(tier("PERSONAL", 500, null)));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가격은 0원(무료)이거나 1,000원 이상이어야 합니다."));

        body.put("tiers", List.of(tier("PERSONAL", -1, null)));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("tiers", List.of());
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        Map<String, Object> noPrice = new HashMap<>();
        noPrice.put("tier", "PERSONAL");
        body.put("tiers", List.of(noPrice));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("가격을 입력해 주세요."));

        executable.put("tiers", List.of(tier("KEY", 29_000, 0)));
        send(post("/api/products"), seller, executable).andExpect(status().isBadRequest());

        // 등급 검사에 실패한 요청은 상품도 남기지 않는다. 남은 것은 위에서 성공한 실행 파일 상품 하나뿐이다.
        assertThat(products.count()).isEqualTo(1);
    }

    @Test
    void invalidDetailsAreRejected() throws Exception {
        Map<String, Object> body = sourceRequest();
        body.remove("type");
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 유형을 선택해 주세요."));

        body = sourceRequest();
        body.put("title", "가".repeat(61));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("제목은 60자까지 쓸 수 있습니다."));

        body = sourceRequest();
        body.put("demoUrl", "javascript:alert(1)");
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("데모 주소는 http:// 또는 https://로 시작해야 합니다."));

        body = sourceRequest();
        body.put("operatingSystems", List.of("Amiga"));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("지원하지 않는 OS입니다: Amiga"));

        body = sourceRequest();
        List<Long> eleven = new ArrayList<>(Collections.nCopies(11, shot1.getId()));
        body.put("screenshotFileIds", eleven);
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        assertThat(products.count()).isZero();
    }

    @Test
    void screenshotsMustBeOwnPublicImages() throws Exception {
        User other = testUsers.createSeller("other@example.com", "다른판매자");
        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of(image(other).getId()));
        send(post("/api/products"), seller, body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("스크린샷을 다시 올려 주세요."));

        body.put("screenshotFileIds", List.of(productFile.getId()));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("screenshotFileIds", List.of(shot1.getId(), shot1.getId()));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());

        body.put("screenshotFileIds", List.of(999_999L));
        send(post("/api/products"), seller, body).andExpect(status().isBadRequest());
    }

    @Test
    void othersProductLooksMissing() throws Exception {
        long id = create(sourceRequest());
        User other = testUsers.createSeller("other@example.com", "다른판매자");

        send(patch("/api/products/" + id), other, sourceRequest()).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/submit"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/hide"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/publish"), other, null).andExpect(status().isNotFound());
        send(post("/api/products/" + id + "/versions"), other,
                Map.of("version", "1.0.0", "changelog", "c", "fileId", privateFile(other).getId())).andExpect(status().isNotFound());
        send(patch("/api/products/999999"), seller, sourceRequest()).andExpect(status().isNotFound());
    }

    @Test
    void submitNeedsScreenshotTierAndFile() throws Exception {
        Map<String, Object> body = sourceRequest();
        body.put("screenshotFileIds", List.of());
        long id = create(body);

        send(post("/api/products/" + id + "/submit"), seller, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("스크린샷을 1장 이상 올려 주세요."));

        send(patch("/api/products/" + id), seller, sourceRequest()).andExpect(status().isOk());
        send(post("/api/products/" + id + "/submit"), seller, null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 파일을 올려 주세요."));

        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.IN_REVIEW);

        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isConflict());
    }

    @Test
    void editRulesFollowStatus() throws Exception {
        long id = create(sourceRequest());
        addVersion(id, "1.0.0");
        send(post("/api/products/" + id + "/submit"), seller, null).andExpect(status().isOk());

        Map<String, Object> edited = sourceRequest();
        edited.put("title", "바뀐 제목");
        send(patch("/api/products/" + id), seller, edited)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("심사 중인 상품은 수정할 수 없습니다."));
        assertThat(products.findById(id).orElseThrow().getTitle()).isEqualTo("Flask 관리자 템플릿");

        productService.reject(id, "설명이 부족합니다.");
        send(patch("/api/products/" + id), seller, edited).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.DRAFT);
        assertThat(products.findById(id).orElseThrow().getTitle()).isEqualTo("바뀐 제목");

        long published = publishedProduct();
        send(patch("/api/products/" + published), seller, edited).andExpect(status().isOk());
        assertThat(statusOf(published)).isEqualTo(ProductStatus.IN_REVIEW);

        edited.put("type", "EXECUTABLE");
        send(patch("/api/products/" + id), seller, edited)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 유형은 바꿀 수 없습니다."));
    }

    @Test
    void removedTiersAreDeactivatedAndCanComeBack() throws Exception {
        long id = create(sourceRequest());

        Map<String, Object> body = sourceRequest();
        body.put("tiers", List.of(tier("COMMERCIAL", 89_000, null)));
        send(patch("/api/products/" + id), seller, body).andExpect(status().isOk());

        List<LicenseTier> afterRemoval = tiers.findByProductId(id);
        assertThat(afterRemoval).hasSize(2);
        assertThat(afterRemoval).filteredOn(t -> t.getTier() == LicenseTierType.PERSONAL).singleElement()
                .satisfies(t -> assertThat(t.isActive()).isFalse());
        assertThat(afterRemoval).filteredOn(t -> t.getTier() == LicenseTierType.COMMERCIAL).singleElement()
                .satisfies(t -> assertThat(t.getPrice()).isEqualTo(89_000));
        assertThat(products.findById(id).orElseThrow().getMinPrice()).isEqualTo(89_000);

        body.put("tiers", List.of(tier("PERSONAL", 30_000, null), tier("COMMERCIAL", 89_000, null)));
        send(patch("/api/products/" + id), seller, body).andExpect(status().isOk());

        List<LicenseTier> afterReturn = tiers.findByProductId(id);
        assertThat(afterReturn).hasSize(2).allMatch(LicenseTier::isActive);
        assertThat(afterReturn).filteredOn(t -> t.getTier() == LicenseTierType.PERSONAL).singleElement()
                .satisfies(t -> assertThat(t.getPrice()).isEqualTo(30_000));
        assertThat(products.findById(id).orElseThrow().getMinPrice()).isEqualTo(30_000);
    }

    @Test
    void versionNeedsOwnPrivateFileAndUniqueName() throws Exception {
        long id = create(sourceRequest());
        User other = testUsers.createSeller("other@example.com", "다른판매자");

        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "c", "fileId", shot1.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("상품 파일을 다시 올려 주세요."));
        send(post("/api/products/" + id + "/versions"), seller,
                Map.of("version", "1.0.0", "changelog", "c", "fileId", privateFile(other).getId())).andExpect(status().isBadRequest());
        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "v 1", "changelog", "c", "fileId", productFile.getId()))
                .andExpect(status().isBadRequest());

        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "첫 버전", "fileId", productFile.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value("1.0.0"));
        send(post("/api/products/" + id + "/versions"), seller, Map.of("version", "1.0.0", "changelog", "다시", "fileId", productFile.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 올린 버전입니다: 1.0.0"));
    }

    @Test
    void newVersionSendsPublishedProductBackToReview() throws Exception {
        long id = publishedProduct();
        addVersion(id, "1.1.0");
        assertThat(statusOf(id)).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void sellerHidesAndPublishesAgain() throws Exception {
        long id = publishedProduct();
        send(post("/api/products/" + id + "/hide"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.HIDDEN);
        send(post("/api/products/" + id + "/publish"), seller, null).andExpect(status().isOk());
        assertThat(statusOf(id)).isEqualTo(ProductStatus.PUBLISHED);

        long draft = create(sourceRequest());
        send(post("/api/products/" + draft + "/hide"), seller, null).andExpect(status().isConflict());
        send(post("/api/products/" + draft + "/publish"), seller, null).andExpect(status().isConflict());
    }
}
