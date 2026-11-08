package kr.ac.mjc.codemarket.common.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

/**
 * 다운로드 링크가 실패하면(2단계 최종 리뷰 M5) 브라우저에는 JSON 대신 이유와 돌아갈 곳이 있는 화면을, 로그인이 끊겼으면 로그인 화면을 보인다.
 * fetch처럼 화면을 바라지 않는 요청은 지금처럼 공통 JSON을 받는다.
 */
class DownloadFailurePageTest extends IntegrationTestBase {

    /** Chromium이 링크를 열 때 보내는 Accept. */
    private static final String BROWSER_ACCEPT =
            "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8";

    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private StoredFileRepository files;
    @Autowired
    private FileStorage storage;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private SessionTerminator terminator;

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

    private String downloadPath() {
        return "/api/products/" + product.getId() + "/versions/" + version.getId() + "/download";
    }

    private String html(MockHttpServletResponse response) throws Exception {
        return response.getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aMissingFileShowsAPageWithTheReasonAndTheWayBack() throws Exception {
        long orderId = testIssues.pay(product, buyer);
        storage.delete(files.findById(version.getFile().getId()).orElseThrow().getStorageKey());

        MockHttpServletResponse response = mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer)))
                        .header("Accept", BROWSER_ACCEPT).header("Sec-Fetch-Site", "same-origin").header("Sec-Fetch-Mode", "navigate"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse();

        assertThat(html(response)).contains("<title>내려받지 못했습니다 — ", "<h1 class=\"page-title\">내려받지 못했습니다</h1>",
                        "파일을 찾을 수 없습니다.", "href=\"/me#purchases\"", "구매 내역으로", "<a href=\"/home\" class=\"btn btn-outline\">홈으로</a>", "김민준", "<main")
                .doesNotContain("\"success\"");
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void refusalsAlsoShowThePageWithTheirOwnStatus() throws Exception {
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", BROWSER_ACCEPT))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("구매한 회원만 내려받을 수 있습니다.")));

        testIssues.pay(product, buyer);
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", BROWSER_ACCEPT)
                        .header("Sec-Fetch-Site", "cross-site").header("Sec-Fetch-Mode", "navigate"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("이 사이트 안에서 내려받아 주세요.")));
    }

    @Test
    void requestsThatDoNotAskForAPageStillGetJson() throws Exception {
        mvc.perform(get(downloadPath()).with(user(testUsers.principal(buyer))).header("Accept", "application/json"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("구매한 회원만 내려받을 수 있습니다."));
        mvc.perform(get("/api/files/999999/download").with(user(testUsers.principal(buyer))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("파일을 찾을 수 없습니다."));
    }

    @Test
    void aChatFileThatCannotBeOpenedLeadsBackToTheChat() throws Exception {
        MockHttpServletResponse response = mvc.perform(get("/api/files/999999/download").with(user(testUsers.principal(buyer)))
                        .header("Accept", BROWSER_ACCEPT))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse();

        assertThat(html(response)).contains("내려받지 못했습니다", "파일을 찾을 수 없습니다.", "href=\"/chat\"", "채팅으로");
    }

    @Test
    void aBrowserWithoutALoginGoesToTheLoginPageButApiCallsGet401() throws Exception {
        mvc.perform(get(downloadPath()).header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login"));
        mvc.perform(get("/api/files/1/download").header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login"));

        mvc.perform(get(downloadPath())).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
        mvc.perform(get("/api/chat/rooms").header("Accept", BROWSER_ACCEPT)).andExpect(status().isUnauthorized());
    }

    @Test
    void theDownloadASignedOutBrowserTriedIsNotFollowedOrConfirmedAfterLogin() throws Exception {
        long orderId = testIssues.pay(product, buyer);
        MockHttpSession session = new MockHttpSession();

        mvc.perform(get(downloadPath()).session(session).header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login"));
        assertThat(session.getAttribute("SPRING_SECURITY_SAVED_REQUEST")).isNotNull();

        mvc.perform(post("/login").session(session).param("email", "buyer@example.com").param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(redirectedUrl("/home"));
        assertThat(orders.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void anEndedSessionOpeningADownloadGoesToTheExpiredLoginPage() throws Exception {
        MockHttpSession session = loginSession("buyer@example.com", TestUsers.PASSWORD);
        terminator.expireSessions(buyer.getId(), null);

        mvc.perform(get(downloadPath()).session(session).header("Accept", BROWSER_ACCEPT)).andExpect(redirectedUrl("/login?expired"));
    }
}
