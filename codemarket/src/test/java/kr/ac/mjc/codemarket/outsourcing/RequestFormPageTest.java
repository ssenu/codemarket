package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 외주 요청서(O02 요청 작성, /outsourcing/new): 지정 요청의 제작자 카드, AI 견적 미리 채우기(스펙 7.4 외주 연결), 권한. */
class RequestFormPageTest extends IntegrationTestBase {

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private long estimate(User member) throws Exception {
        String body = mvc.perform(post("/api/ai/estimates").with(csrf()).with(user(testUsers.principal(member))).session(new MockHttpSession())
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("input", "미용실 예약 앱이 필요해요", "platform", "MOBILE"))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return ((Number) JsonPath.read(body, "$.data.id")).longValue();
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aDesignatedFormShowsTheSellerAndIsFilledFromTheEstimate() throws Exception {
        long id = estimate(client);

        String html = page(get("/outsourcing/new").param("sellerId", String.valueOf(seller.getId())).param("estimateId", String.valueOf(id))
                .with(user(testUsers.principal(client))));

        assertThat(html).contains("제작자에게 외주 요청", "받는 제작자", "이서연", "data-target-seller-id=\"" + seller.getId() + "\"",
                        "data-estimate-id=\"" + id + "\"", "미용실 예약 앱이 필요해요</textarea>", "₩5,700,000 ~ ₩10,100,000",
                        "value=\"5700000\"", "value=\"10100000\"", "/ai/estimate?result=" + id, "요청 보내고 대화 시작",
                        "/js/outsourcing-form.js", "/css/outsourcing.css", "min=\"2026-11-16\"")
                .containsPattern("value=\"MOBILE\"\\s+checked");
    }

    @Test
    void aPublicFormWithoutAnEstimateStartsEmpty() throws Exception {
        String html = page(get("/outsourcing/new").with(user(testUsers.principal(client))));

        assertThat(html).contains("공개 요청 올리기", "요청 등록하기", "value=\"WEB\"", "value=\"MOBILE\"", "value=\"PC\"", "value=\"OTHER\"")
                .doesNotContain("data-target-seller-id", "data-estimate-id", "받는 제작자", "checked");
    }

    @Test
    void theFormRefusesSellersWhoCannotReceiveRequestsAndOtherPeoplesEstimates() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User other = testUsers.create("other@example.com", "이하은");
        long others = estimate(other);

        mvc.perform(get("/outsourcing/new").param("sellerId", String.valueOf(plain.getId())).with(user(testUsers.principal(client))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/new").param("estimateId", String.valueOf(others)).with(user(testUsers.principal(client))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/new").param("sellerId", String.valueOf(seller.getId())).with(user(testUsers.principal(seller))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousVisitorsAreSentToLogin() throws Exception {
        mvc.perform(get("/outsourcing/new")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
