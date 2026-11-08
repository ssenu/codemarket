package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅 화면(O03)과 문의하기 버튼(M02, O01): 대화 목록, 안 읽은 수, 요청서 카드, 가림 안내, 계약 요약, 탈퇴한 상대. */
class ChatPageTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private void say(User as, String text) throws Exception {
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", text)))).andExpect(status().isOk());
    }

    @Test
    void theRoomShowsTheRequestTheMaskingNoticeAndTheConversationList() throws Exception {
        User other = testUsers.createSeller("other@example.com", "박지훈");
        outsourcing.inquiryRoom(client, other);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(client))));

        assertThat(html).contains("data-room-id=\"" + roomId + "\"", "/js/chat.js", "/css/chat.css", "이서연", "요청 · 미용실 예약 앱",
                        "#i-file-text", "</svg> 외주 요청서", "미용실 예약 앱 요구사항", "웹 · 예산 ₩1,000,000 ~ ₩2,000,000 · 모집 중",
                        "계약 결제 전에는 전화번호, 이메일, 계좌번호, 메신저 ID가 자동으로 가려집니다.", "id=\"chat-form\"", "maxlength=\"2000\"", "enterkeyhint=\"enter\"",
                        "href=\"/chat/" + roomId + "\"", "미용실 예약 앱 · 협의 중", "박지훈", "문의", "href=\"/creators/" + seller.getId() + "\"",
                        "제작자가 견적을 보내면")
                .containsPattern("class=\"conv active\"[^>]*href=\"/chat/" + roomId + "\"|href=\"/chat/" + roomId + "\"[^>]*class=\"conv active\"");
    }

    @Test
    void unreadCountsShowInTheListUntilTheRoomIsRead() throws Exception {
        say(client, "안녕하세요");
        say(client, "견적 부탁드려요");

        String sellerView = page(get("/chat").with(user(testUsers.principal(seller))));
        assertThat(sellerView).contains("안 읽음 3", "aria-label=\"안 읽은 메시지 3\"", "왼쪽에서 대화를 고르세요.", "견적 부탁드려요");

        String clientView = page(get("/chat").with(user(testUsers.principal(client))));
        assertThat(clientView).contains("안 읽음 0").doesNotContain("안 읽은 메시지");

        long last = messages.findMaxIdByRoomId(roomId).orElseThrow();
        mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", last)))).andExpect(status().isOk());
        assertThat(page(get("/chat").with(user(testUsers.principal(seller))))).contains("안 읽음 0").doesNotContain("안 읽은 메시지");
    }

    @Test
    void outsidersGetNotFoundAndVisitorsAreSentToLogin() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");

        mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(outsider)))).andExpect(status().isNotFound());
        mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(testUsers.createAdmin("admin@example.com", "운영자")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/chat")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
        assertThat(page(get("/chat").with(user(testUsers.principal(outsider))))).contains("아직 대화가 없습니다.");
    }

    @Test
    void aWithdrawnCounterpartClosesTheInput() throws Exception {
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(seller))));

        assertThat(html).contains("탈퇴한 회원", "탈퇴한 회원에게는 메시지를 보낼 수 없습니다.", "요구사항을 맞췄으면 견적을 보내 주세요.")
                .doesNotContain("id=\"chat-form\"");
    }

    @Test
    void aPaidContractAppearsBesideTheChatAndEndsMasking() throws Exception {
        long contractId = outsourcing.paidContract(roomId);

        String html = page(get("/chat/" + roomId).with(user(testUsers.principal(seller))));

        assertThat(html).contains("계약 진행 페이지", "href=\"/contracts/" + contractId + "\"", "테스트 계약", "진행 중", "마일스톤 0/2",
                        "보관 중", "₩1,000,000", "테스트 계약 · 진행 중")
                .doesNotContain("자동으로 가려집니다", "href=\"/creators/" + client.getId() + "\"");
    }

    @Test
    void inquiryAndRequestButtonsAreOfferedToOtherPeople() throws Exception {
        Product product = testProducts.published(seller, "Next.js 쇼핑몰 스타터", 89_000);

        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(client)))))
                .contains("data-inquiry", "data-seller-id=\"" + seller.getId() + "\"", "href=\"/outsourcing/new?sellerId=" + seller.getId() + "\"",
                        "외주 요청하기", "/js/inquiry.js");
        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(seller)))))
                .contains("프로필 수정").doesNotContain("data-inquiry", "/outsourcing/new?sellerId=");
        assertThat(page(get("/products/" + product.getId()).with(user(testUsers.principal(client)))))
                .contains("판매자에게 문의하기", "data-product-id=\"" + product.getId() + "\"", "/js/inquiry.js");
        assertThat(page(get("/products/" + product.getId()))).contains("판매자에게 문의하기");
        assertThat(page(get("/products/" + product.getId()).with(user(testUsers.principal(seller))))).doesNotContain("data-inquiry");

        tx.executeWithoutResult(status -> sellers.findByUserId(seller.getId()).ifPresent(SellerProfile::stopOutsourcing));
        assertThat(page(get("/creators/" + seller.getId()).with(user(testUsers.principal(client)))))
                .contains("data-inquiry").doesNotContain("/outsourcing/new?sellerId=");
    }
}
