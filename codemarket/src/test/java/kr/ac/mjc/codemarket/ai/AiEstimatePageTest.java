package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.ai.dto.AiRequests.EstimateRequest;
import kr.ac.mjc.codemarket.ai.dto.EstimatePrefill;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.ai.service.AiEstimateService;
import kr.ac.mjc.codemarket.ai.service.SampleEstimate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** A01: 폼과 남은 횟수, 이 세션의 결과, 고정 예시, 회원 본인의 재열람, 추천과 외주 요청 링크, 이스케이프, 외주 요청서의 미리 채우기. */
class AiEstimatePageTest extends IntegrationTestBase {

    @Autowired
    private AiEstimateService estimateService;
    @Autowired
    private AiEstimateQueryService queries;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private TransactionTemplate tx;

    /** API로 견적을 만든다. member가 null이면 비회원이다. session에 견적 id가 남는다. */
    private long create(MockHttpSession session, User member, String input) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/ai/estimates").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("input", input, "platform", "WEB")));
        if (member != null) {
            request = request.with(user(testUsers.principal(member)));
        }
        String body = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void anyoneSeesTheFormAndHowManyEstimatesAreLeftToday() throws Exception {
        String empty = page(get("/ai/estimate"));

        assertThat(empty).contains("어떤 프로그램이 필요하세요?", "maxlength=\"2000\"", "value=\"WEB\"", "value=\"MOBILE\"",
                        "value=\"PC\"", "value=\"OTHER\"", "잘 모르겠어요", "비회원 하루 3회 · 회원 하루 20회 무료 (오늘 3회 남음)",
                        "/js/ai-estimate.js", "/css/ai.css")
                .doesNotContain("id=\"result\"");

        create(new MockHttpSession(), null, "쇼핑몰");
        User member = testUsers.create("buyer@example.com", "김민준");

        assertThat(page(get("/ai/estimate"))).contains("(오늘 2회 남음)");
        assertThat(page(get("/ai/estimate").with(user(testUsers.principal(member))))).contains("(오늘 20회 남음)");
    }

    @Test
    void guestSeesTheResultMadeInThisSessionAndNobodyElseDoes() throws Exception {
        MockHttpSession session = new MockHttpSession();
        long id = create(session, null, "쇼핑몰을 만들고 싶어요");

        String result = page(get("/ai/estimate").param("result", String.valueOf(id)).session(session));

        assertThat(result).contains("id=\"result\"", "기능 5개", "대학생·초급", "시급 12,000원 기준", "₩460,000 ~ ₩700,000",
                "시급 25,000원 기준", "₩960,000 ~ ₩1,440,000", "시급 45,000원 기준", "₩1,720,000 ~ ₩2,600,000", "약 48시간", "약 6일",
                "중급 개발자 이상을 추천해요", "예상 금액은 참고용이며, 실제 금액은 제작자의 견적 카드로 정해집니다.", "24시간 · 50%",
                "상품 관리", "상품 등록과 재고", ">상</span>", "8시간 · 17%", "4시간 · 8%", "디자인 수준",
                "참고용 예상치", "자동으로 채워져요", "href=\"/outsourcing/new?estimateId=" + id + "\"", "쇼핑몰을 만들고 싶어요</textarea>",
                "value=\"WEB\" checked=\"checked\"");
        mvc.perform(get("/ai/estimate").param("result", String.valueOf(id)).session(new MockHttpSession()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/ai/estimate").param("result", "999999").session(session)).andExpect(status().isNotFound());
    }

    @Test
    void recommendationsShowTheirReasonsAndLinkToTheRequestForm() throws Exception {
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).orElseThrow()
                .update(SellerType.BUSINESS, "웹 · 커머스 전문", "소개", null, true, null, null, List.of("Next.js", "AWS")));
        testProducts.published(seller, ProductType.SOURCE, ProductCategory.WEB_TEMPLATE, "쇼핑몰 스타터", 89_000, p -> {
            p.updateDetails(ProductCategory.WEB_TEMPLATE, "쇼핑몰 스타터", "요약", "소개", null, List.of(), List.of("Windows"), List.of("Next.js"));
            p.updateRating(new BigDecimal("4.6"), 128);
        });
        MockHttpSession session = new MockHttpSession();
        long id = create(session, null, "쇼핑몰");

        String result = page(get("/ai/estimate").param("result", String.valueOf(id)).session(session));

        assertThat(result).contains("쇼핑몰 스타터", "카테고리 일치: 웹 템플릿 · 태그 일치: Next.js", "이서연", "웹 · 커머스 전문",
                "태그 일치: Next.js", "href=\"/creators/" + seller.getId() + "\"",
                "href=\"/outsourcing/new?sellerId=" + seller.getId() + "&amp;estimateId=" + id + "\"",
                "href=\"/market?category=WEB_TEMPLATE\"");
    }

    @Test
    void theFixedSampleIsShownWithTheFailureNoticeAndPrefillsNothing() throws Exception {
        String sample = page(get("/ai/estimate").param("sample", ""));

        assertThat(sample).contains("AI 연결에 실패해 예시를 보여 드립니다", "예약하기", "₩240,000 ~ ₩380,000", "₩520,000 ~ ₩780,000", "₩930,000 ~ ₩1,410,000",
                        "약 26시간", "약 4일", "대학생·초급 개발자도 충분히 만들 수 있어요", ">아주 쉬움</span>",
                        "참고용 예상치", "href=\"/outsourcing/new\"", "value=\"\" checked=\"checked\"")
                .doesNotContain("estimateId=", SampleEstimate.INPUT, "자동으로 채워져요");
    }

    @Test
    void aSavedEstimateReopensOnlyForTheMemberWhoMadeIt() throws Exception {
        User owner = testUsers.create("owner@example.com", "김민준");
        User other = testUsers.create("other@example.com", "이하은");
        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        long id = create(new MockHttpSession(), owner, "예약 앱");
        long guestMade = create(new MockHttpSession(), null, "비회원 견적");

        assertThat(page(get("/ai/estimate/" + id).with(user(testUsers.principal(owner)))))
                .contains("예약 앱</textarea>", "₩960,000 ~ ₩1,440,000", "href=\"/outsourcing/new?estimateId=" + id + "\"");
        mvc.perform(get("/ai/estimate/" + id).with(user(testUsers.principal(other)))).andExpect(status().isNotFound());
        mvc.perform(get("/ai/estimate/" + id).with(user(testUsers.principal(admin)))).andExpect(status().isNotFound());
        mvc.perform(get("/ai/estimate/" + guestMade).with(user(testUsers.principal(owner)))).andExpect(status().isNotFound());
        mvc.perform(get("/ai/estimate/" + id)).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }

    @Test
    void whatTheUserAndTheAiWroteIsEscaped() throws Exception {
        ai.answer(AiAnalysis.estimated(List.of(new Feature("<script>alert(1)</script>", "<b>굵게</b>", Difficulty.HIGH)),
                List.of(new Factor("<i>요인</i>", "설명")), ProductCategory.ETC, List.of("<svg>")));
        MockHttpSession session = new MockHttpSession();
        long id = create(session, null, "<img src=x onerror=alert(1)>");

        String result = page(get("/ai/estimate").param("result", String.valueOf(id)).session(session));

        assertThat(result).contains("&lt;script&gt;alert(1)&lt;/script&gt;", "&lt;b&gt;굵게&lt;/b&gt;", "&lt;i&gt;요인&lt;/i&gt;",
                        "&lt;img src=x onerror=alert(1)&gt;")
                .doesNotContain("<script>alert(1)", "<img src=x", "<b>굵게", "<i>요인");
    }

    @Test
    void outsourcingPrefillIsForTheOwnerOrTheSessionThatMadeItEvenAfterLogin() throws Exception {
        User owner = testUsers.create("owner@example.com", "김민준");
        User other = testUsers.create("other@example.com", "이하은");
        long mine = estimateService.estimate(new EstimateRequest("예약 앱", Platform.MOBILE), owner.getId(), "10.0.0.1").estimateId();

        EstimatePrefill prefill = queries.prefill(mine, owner.getId(), List.of());

        assertThat(prefill).isEqualTo(new EstimatePrefill(mine, "예약 앱", Platform.MOBILE, 960_000, 1_440_000));
        assertThatThrownBy(() -> queries.prefill(mine, other.getId(), List.of()))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        // 회원이 만든 견적의 id가 세션 목록에 있어도(같은 브라우저에서 로그아웃하고 다른 사람이 로그인) 비회원 때 만든 것이 아니면 열리지 않는다.
        assertThatThrownBy(() -> queries.prefill(mine, other.getId(), List.of(mine)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> queries.prefill(mine, null, List.of(mine)))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));

        MockHttpSession session = new MockHttpSession();
        long guestMade = create(session, null, "비회원 견적");
        assertThatThrownBy(() -> queries.prefill(guestMade, null, List.of()))
                .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
        MockHttpSession loggedIn = (MockHttpSession) mvc.perform(post("/login").param("email", "other@example.com")
                        .param("password", TestUsers.PASSWORD).with(csrf()).session(session))
                .andReturn().getRequest().getSession(false);

        assertThat(AiSessionEstimates.ids(loggedIn)).containsExactly(guestMade);
        assertThat(queries.prefill(guestMade, other.getId(), AiSessionEstimates.ids(loggedIn)).input()).isEqualTo("비회원 견적");
        assertThat(page(get("/ai/estimate").param("result", String.valueOf(guestMade)).session(loggedIn))).contains("비회원 견적</textarea>");
    }
}
