package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 요청(스펙 7.5): 지정 요청은 채팅방과 함께, 공개 요청은 게시판으로. 받을 수 있는 제작자, 입력 검사, 연락처 가림, AI 견적 첨부. */
class OutsourcingRequestApiTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private static Map<String, Object> form(String title, Long targetSellerId) {
        Map<String, Object> body = new HashMap<>();
        body.put("title", title);
        body.put("body", "손님은 앱으로 예약하고 사장님은 웹에서 예약을 관리합니다.");
        body.put("platform", "MOBILE");
        body.put("budgetMin", 3_000_000);
        body.put("budgetMax", 5_000_000);
        body.put("dueDate", "2026-12-31");
        body.put("targetSellerId", targetSellerId);
        return body;
    }

    private ResultActions create(User as, Map<String, Object> body) throws Exception {
        return create(as, body, new MockHttpSession());
    }

    private ResultActions create(User as, Map<String, Object> body, MockHttpSession session) throws Exception {
        return mvc.perform(post("/api/outsourcing/requests").with(user(testUsers.principal(as))).with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long idOf(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    /** API로 AI 견적을 만든다. member가 null이면 비회원이고, session에 견적 id가 남는다. */
    private long estimate(User member, MockHttpSession session) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/ai/estimates").with(csrf()).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("input", "미용실 예약 앱", "platform", "MOBILE")));
        if (member != null) {
            request = request.with(user(testUsers.principal(member)));
        }
        return idOf(mvc.perform(request).andExpect(status().isOk()), "$.data.id");
    }

    private List<String> notifications() {
        return jdbc.queryForList("select concat(user_id, ' ', type, ' ', message, ' ', link) from notification order by id", String.class);
    }

    @Test
    void designatedRequestOpensARoomWithTheSellerAndTellsTheSeller() throws Exception {
        ResultActions result = create(client, form("미용실 예약 관리 앱", seller.getId())).andExpect(status().isOk());
        long requestId = idOf(result, "$.data.id");
        long roomId = idOf(result, "$.data.roomId");
        result.andExpect(jsonPath("$.data.url").value("/chat/" + roomId));

        tx.executeWithoutResult(status -> {
            OutsourcingRequest request = requests.findById(requestId).orElseThrow();
            assertThat(request.getTargetSeller().getId()).isEqualTo(seller.getId());
            assertThat(request.getStatus()).isEqualTo(RequestStatus.OPEN);
            assertThat(request.getPlatform()).isEqualTo(Platform.MOBILE);
            assertThat(request.getBudgetMin()).isEqualTo(3_000_000L);
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            assertThat(room.getClient().getId()).isEqualTo(client.getId());
            assertThat(room.getSeller().getId()).isEqualTo(seller.getId());
            assertThat(room.getRequest().getId()).isEqualTo(requestId);
            assertThat(room.getLastMessageAt()).isEqualTo(LocalDateTime.now(clock));
            // 요청을 보낸 의뢰인에게는 자기가 한 일이라 읽은 것으로, 제작자에게는 안 읽은 것으로 남는다.
            assertThat(room.getClientLastReadId()).isEqualTo(jdbc.queryForObject("select max(id) from message", Long.class));
            assertThat(room.getSellerLastReadId()).isNull();
        });
        assertThat(jdbc.queryForList("select concat(type, '|', body) from message where room_id = ?", String.class, roomId))
                .containsExactly("SYSTEM|김민준님이 외주를 요청했습니다: 미용실 예약 관리 앱");
        assertThat(notifications()).containsExactly(
                seller.getId() + " REQUEST_RECEIVED 김민준님이 '미용실 예약 관리 앱' 외주를 요청했습니다. /chat/" + roomId);
    }

    @Test
    void publicRequestGoesToTheBoardWithoutARoom() throws Exception {
        ResultActions result = create(client, form("헬스장 출석 앱", null)).andExpect(status().isOk());
        long requestId = idOf(result, "$.data.id");

        result.andExpect(jsonPath("$.data.url").value("/outsourcing/" + requestId)).andExpect(jsonPath("$.data.roomId").doesNotExist());
        tx.executeWithoutResult(status -> assertThat(requests.findById(requestId).orElseThrow().isPublicRequest()).isTrue());
        assertThat(rooms.count()).isZero();
        assertThat(notifications()).isEmpty();
    }

    @Test
    void onlyActiveSellersWhoTakeOutsourcingReceiveRequests() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        create(client, form("요청", plain.getId())).andExpect(status().isNotFound());
        create(client, form("요청", leaving.getId())).andExpect(status().isNotFound());
        create(client, form("요청", off.getId())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("지금은 외주를 받지 않는 제작자입니다."));
        create(seller, form("요청", seller.getId())).andExpect(status().isForbidden());

        assertThat(requests.count()).isZero();
        assertThat(rooms.count()).isZero();
    }

    @Test
    void invalidRequestsAreRejected() throws Exception {
        Map<String, Object> blankTitle = form(" ", null);
        Map<String, Object> noPlatform = form("요청", null);
        noPlatform.put("platform", null);
        Map<String, Object> reversed = form("요청", null);
        reversed.put("budgetMin", 5_000_000);
        reversed.put("budgetMax", 3_000_000);
        Map<String, Object> past = form("요청", null);
        past.put("dueDate", "2026-11-15");
        Map<String, Object> tooSmall = form("요청", null);
        tooSmall.put("budgetMin", 500);

        create(client, blankTitle).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("제목을 입력해 주세요."));
        create(client, noPlatform).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("플랫폼을 골라 주세요."));
        create(client, reversed).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("예산 최소 금액이 최대 금액보다 큽니다."));
        create(client, past).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("희망 마감일은 오늘이나 그 뒤로 골라 주세요."));
        create(client, tooSmall).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("예산은 1,000원 이상으로 입력해 주세요."));

        Map<String, Object> today = form("오늘 마감", null);
        today.put("dueDate", "2026-11-16");
        create(client, today).andExpect(status().isOk());
        assertThat(requests.count()).isEqualTo(1);
    }

    @Test
    void contactDetailsInTheTitleAndBodyAreMaskedBeforeSaving() throws Exception {
        Map<String, Object> body = form("앱 제작 010-1234-5678", null);
        body.put("body", "자세한 건 메일 salon@gmail.com 으로 주세요.");

        long id = idOf(create(client, body).andExpect(status().isOk()), "$.data.id");

        OutsourcingRequest saved = requests.findById(id).orElseThrow();
        assertThat(saved.getTitle()).isEqualTo("앱 제작 ***");
        assertThat(saved.getBody()).isEqualTo("자세한 건 메일 *** 으로 주세요.");
        assertThat(jdbc.queryForObject("select count(*) from outsourcing_request where title like '%5678%' or body like '%salon@%'",
                Long.class)).isZero();
    }

    @Test
    void anAiEstimateIsAttachedOnlyWhenTheClientCanReadIt() throws Exception {
        User other = testUsers.create("other@example.com", "이하은");
        long mine = estimate(client, new MockHttpSession());
        long others = estimate(other, new MockHttpSession());
        MockHttpSession guestSession = new MockHttpSession();
        long guestMade = estimate(null, guestSession);

        Map<String, Object> withMine = form("내 견적", null);
        withMine.put("aiEstimateId", mine);
        Map<String, Object> withOthers = form("남의 견적", null);
        withOthers.put("aiEstimateId", others);
        Map<String, Object> withGuestMade = form("비회원 때 만든 견적", null);
        withGuestMade.put("aiEstimateId", guestMade);

        long attached = idOf(create(client, withMine).andExpect(status().isOk()), "$.data.id");
        create(client, withOthers).andExpect(status().isNotFound());
        long fromSession = idOf(create(client, withGuestMade, guestSession).andExpect(status().isOk()), "$.data.id");

        tx.executeWithoutResult(status -> {
            assertThat(requests.findById(attached).orElseThrow().getAiEstimate().getId()).isEqualTo(mine);
            assertThat(requests.findById(fromSession).orElseThrow().getAiEstimate().getId()).isEqualTo(guestMade);
        });
        assertThat(requests.count()).isEqualTo(2);
    }

    @Test
    void anonymousVisitorsMustLogInFirst() throws Exception {
        mvc.perform(post("/api/outsourcing/requests").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(form("요청", null))))
                .andExpect(status().isUnauthorized());
    }
}
