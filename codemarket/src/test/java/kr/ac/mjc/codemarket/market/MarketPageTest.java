package kr.ac.mjc.codemarket.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketPage;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class MarketPageTest extends IntegrationTestBase {

    @Autowired
    private ProductRepository products;

    private User seller;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private MarketPage market(MockHttpServletRequestBuilder request) throws Exception {
        return (MarketPage) mvc.perform(request).andExpect(status().isOk()).andReturn().getModelAndView().getModel().get("market");
    }

    private static List<String> titles(MarketPage page) {
        return page.products().stream().map(ProductCard::title).toList();
    }

    @Test
    void anonymousSeesOnlyPublishedProducts() throws Exception {
        testProducts.published(seller, "공개 상품", 10_000);
        Product draft = new Product(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "임시 저장 상품", "요약", "설명");
        products.save(draft);
        Product hidden = testProducts.published(seller, "숨긴 상품", 10_000);
        hidden.hide();
        products.save(hidden);

        MarketPage page = market(get("/market"));
        assertThat(titles(page)).containsExactly("공개 상품");
        assertThat(page.total()).isEqualTo(1);
    }

    @Test
    void searchLooksAtTitleAndSummaryAndTreatsWildcardsAsText() throws Exception {
        testProducts.published(seller, "ExcelBot Pro", 29_000);
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "보고서 도구", 10_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "보고서 도구", "엑셀 보고서 자동 생성", "설명", null, List.of(), List.of(), List.of()));
        testProducts.published(seller, "100% 무료 같은 유료", 1_000);

        assertThat(titles(market(get("/market").param("q", "excelbot")))).containsExactly("ExcelBot Pro");
        assertThat(titles(market(get("/market").param("q", "엑셀")))).containsExactly("보고서 도구");
        assertThat(titles(market(get("/market").param("q", "%")))).containsExactly("100% 무료 같은 유료");
        assertThat(titles(market(get("/market").param("q", "_")))).isEmpty();
    }

    @Test
    void filtersCombineAcrossGroupsAndMatchAnyWithinGroup() throws Exception {
        testProducts.published(seller, ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "윈도우 자동화", 29_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "윈도우 자동화", "요약", "설명", null, List.of(), List.of("Windows"), List.of("C#")));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "웹 템플릿", 89_000,
                p -> p.updateDetails(ProductCategory.WEB_TEMPLATE, "웹 템플릿", "요약", "설명", null, List.of(), List.of("Web", "Linux"), List.of("Next.js")));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.GAME, "리눅스 게임", 15_000,
                p -> p.updateDetails(ProductCategory.GAME, "리눅스 게임", "요약", "설명", null, List.of(), List.of("Linux"), List.of("C#")));

        assertThat(titles(market(get("/market").param("category", "AUTOMATION", "GAME")))).containsExactlyInAnyOrder("윈도우 자동화", "리눅스 게임");
        assertThat(titles(market(get("/market").param("type", "SOURCE")))).containsExactlyInAnyOrder("웹 템플릿", "리눅스 게임");
        assertThat(titles(market(get("/market").param("minPrice", "20000").param("maxPrice", "90000"))))
                .containsExactlyInAnyOrder("윈도우 자동화", "웹 템플릿");
        assertThat(titles(market(get("/market").param("os", "Linux")))).containsExactlyInAnyOrder("웹 템플릿", "리눅스 게임");
        assertThat(titles(market(get("/market").param("os", "Linux").param("tech", "C#")))).containsExactly("리눅스 게임");
        assertThat(titles(market(get("/market").param("type", "SOURCE").param("category", "AUTOMATION")))).isEmpty();
    }

    @Test
    void freeFilterKeepsOnlyProductsWhoseCheapestTierIsFree() throws Exception {
        Product free = testProducts.published(seller, "무료 도구", 0);
        Product mixed = testProducts.published(seller, "무료 개인용 유료 상업용", 0);
        testProducts.tier(mixed, LicenseTierType.COMMERCIAL, 50_000, null);
        testProducts.published(seller, "유료 도구", 1_000);

        MarketPage page = market(get("/market").param("free", "true"));
        assertThat(titles(page)).containsExactlyInAnyOrder("무료 도구", "무료 개인용 유료 상업용");
        assertThat(page.total()).isEqualTo(2);
        assertThat(page.filterCount()).isEqualTo(1);
        assertThat(page.activeFilters()).extracting(MarketPage.ActiveFilter::label).containsExactly("무료");
        assertThat(page.activeFilters().getFirst().removeUrl()).isEqualTo("/market");
        assertThat(market(get("/market")).filterCount()).isZero();
        assertThat(titles(market(get("/market")))).hasSize(3);
        assertThat(titles(market(get("/market").param("free", "false")))).hasSize(3);
        assertThat(free.getId()).isPositive();

        mvc.perform(get("/market").param("free", "true"))
                .andExpect(content().string(allOf(
                        containsString("name=\"free\" value=\"true\" checked"),
                        containsString("무료만"),
                        containsString("<input type=\"hidden\" name=\"free\" value=\"true\">"),
                        containsString("class=\"price\">무료<"),
                        not(containsString("₩0")))));
        mvc.perform(get("/market")).andExpect(content().string(allOf(containsString("name=\"free\" value=\"true\""),
                not(containsString("name=\"free\" value=\"true\" checked")))));
    }

    @Test
    void sortOptionsOrderResults() throws Exception {
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "많이 팔림", 50_000, p -> {
            for (int i = 0; i < 5; i++) {
                p.increaseSales();
            }
            p.updateRating(new BigDecimal("4.0"), 10);
        });
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "평점 높음", 30_000,
                p -> p.updateRating(new BigDecimal("4.9"), 3));
        clock.advance(Duration.ofDays(1));
        testProducts.published(seller, "최신", 10_000);

        assertThat(titles(market(get("/market")))).containsExactly("많이 팔림", "최신", "평점 높음");
        assertThat(titles(market(get("/market").param("sort", "rating")))).containsExactly("평점 높음", "많이 팔림", "최신");
        assertThat(titles(market(get("/market").param("sort", "price")))).containsExactly("최신", "평점 높음", "많이 팔림");
        assertThat(titles(market(get("/market").param("sort", "latest"))).getFirst()).isEqualTo("최신");
    }

    @Test
    void twentyProductsPerPage() throws Exception {
        for (int i = 1; i <= 21; i++) {
            testProducts.published(seller, "상품 " + i, 1_000 + i);
        }
        MarketPage first = market(get("/market").param("sort", "price"));
        assertThat(first.products()).hasSize(20);
        assertThat(first.total()).isEqualTo(21);
        assertThat(first.pages()).extracting(MarketPage.PageLink::number).containsExactly(1, 2);
        assertThat(first.nextUrl()).isEqualTo("/market?sort=price&page=2");
        assertThat(first.previousUrl()).isNull();

        MarketPage second = market(get("/market").param("sort", "price").param("page", "2"));
        assertThat(titles(second)).containsExactly("상품 21");
        assertThat(second.previousUrl()).isEqualTo("/market?sort=price");

        assertThat(market(get("/market").param("page", "99")).products()).isEmpty();
    }

    @Test
    void cardShowsLowestPriceSellerAndLatestVersion() throws Exception {
        Product product = testProducts.published(seller, "Next.js 쇼핑몰", 89_000);
        testProducts.tier(product, LicenseTierType.COMMERCIAL, 190_000, null);
        testProducts.version(product, "1.1.0");

        ProductCard card = market(get("/market")).products().getFirst();
        assertThat(card.priceFrom()).isTrue();
        assertThat(card.meta()).isEqualTo("박지훈 · v1.1.0");
        assertThat(card.thumbUrl()).isNull();

        mvc.perform(get("/market"))
                .andExpect(content().string(allOf(
                        containsString("₩89,000~"),
                        containsString("리뷰 없음"),
                        containsString("href=\"/products/" + product.getId() + "\""))));
    }

    @Test
    void firstScreenshotBecomesThumbnail() throws Exception {
        long imageId = testProducts.image(seller).getId();
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "스크린샷 있음", 10_000,
                p -> p.updateDetails(ProductCategory.AUTOMATION, "스크린샷 있음", "요약", "설명", null, List.of(imageId), List.of(), List.of()));
        assertThat(market(get("/market")).products().getFirst().thumbUrl()).isEqualTo("/files/" + imageId);
    }

    @Test
    void pageShowsFiltersCountsAndRemovableTags() throws Exception {
        testProducts.published(seller, "자동화 도구", 10_000);
        mvc.perform(get("/market").param("category", "AUTOMATION").param("q", "도구"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("id=\"market-filters\""),
                        containsString("name=\"category\" value=\"AUTOMATION\" checked"),
                        containsString("<span>업무 자동화</span>"),
                        containsString("href=\"/market?q=%EB%8F%84%EA%B5%AC\""),
                        containsString("<span>검색: 도구</span>"), containsString("#i-x"),
                        containsString("/js/market.js"))));
    }

    @Test
    void emptyResultExplainsWhatToDo() throws Exception {
        mvc.perform(get("/market").param("q", "없는 상품"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("조건에 맞는 상품이 없습니다.")));
    }

    @Test
    void brokenParametersShowThePageInsteadOfAnError() throws Exception {
        testProducts.published(seller, "상품", 10_000);
        MarketPage page = market(get("/market").param("category", "NOPE").param("minPrice", "abc").param("page", "-3").param("sort", "x"));
        assertThat(titles(page)).containsExactly("상품");
    }

    @Test
    void marketHasItsOwnSearchBoxKeepingTheQueryAndFilters() throws Exception {
        mvc.perform(get("/market").param("q", "엑셀").param("category", "AUTOMATION").param("os", "Windows"))
                .andExpect(content().string(allOf(
                        containsString("class=\"market-search\""),
                        containsString("name=\"q\" value=\"엑셀\""),
                        containsString("<input type=\"hidden\" name=\"category\" value=\"AUTOMATION\">"),
                        containsString("<input type=\"hidden\" name=\"os\" value=\"Windows\">"))));
    }

    @Test
    void filterButtonShowsTheAppliedCountAndTheSheetHasCloseAndSubmit() throws Exception {
        mvc.perform(get("/market").param("category", "AUTOMATION").param("type", "SOURCE").param("maxPrice", "30000"))
                .andExpect(content().string(allOf(
                        containsString("aria-expanded=\"false\""),
                        containsString("aria-controls=\"market-filter-sheet\""),
                        containsString("필터<span class=\"filter-count\">3</span>"),
                        containsString("id=\"market-filter-sheet\""),
                        containsString("class=\"sheet-head\""),
                        containsString("aria-label=\"닫기\""),
                        containsString("class=\"sheet-foot\""),
                        containsString("결과 보기"))));
        mvc.perform(get("/market"))
                .andExpect(content().string(allOf(containsString("data-sheet-toggle=\"market-filter-sheet\""),
                        org.hamcrest.Matchers.not(containsString("filter-count")))));
    }
}
