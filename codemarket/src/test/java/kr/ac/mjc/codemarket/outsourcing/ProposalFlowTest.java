package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 공개 요청의 제안(스펙 7.5): 판매자는 요청마다 하나, 의뢰인이 고르면 채팅방이 열리고 여러 제안을 고를 수 있다. 의뢰인은 언제든 마감한다. */
class ProposalFlowTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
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
    @Autowired
    private UserRepository users;

    private User client;
    private User seller;
    private long requestId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        requestId = requestService.create(client.getId(), new CreateRequest("헬스장 출석 앱", "QR로 출석합니다.", Platform.MOBILE, 4_000_000L,
                6_000_000L, null, null, null), List.of()).id();
    }

    private ResultActions propose(User as, long id, Long price, String message) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("price", price);
        body.put("message", message);
        return mvc.perform(post("/api/outsourcing/requests/" + id + "/proposals").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long proposed(User as) throws Exception {
        return id(propose(as, requestId, 4_500_000L, "8주 안에 끝낼 수 있습니다.").andExpect(status().isOk()), "$.data.id");
    }

    private ResultActions select(User as, long proposalId) throws Exception {
        return mvc.perform(post("/api/proposals/" + proposalId + "/select").with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions close(User as, long id) throws Exception {
        return mvc.perform(post("/api/outsourcing/requests/" + id + "/close").with(user(testUsers.principal(as))).with(csrf()));
    }

    private static long id(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    @Test
    void aSellerProposesOnceAndTheClientIsNotified() throws Exception {
        long proposalId = id(propose(seller, requestId, 4_500_000L, "연락은 010-1234-5678로 주세요").andExpect(status().isOk()), "$.data.id");

        assertThat(proposals.findById(proposalId).orElseThrow().getMessage()).isEqualTo("연락은 ***로 주세요");
        propose(seller, requestId, 4_000_000L, "다시 제안").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 이 요청에 제안했습니다."));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'PROPOSAL_RECEIVED'",
                String.class)).containsExactly(client.getId() + " '헬스장 출석 앱' 요청에 새 제안이 왔습니다. (박지훈님, ₩4,500,000) /outsourcing/" + requestId);
    }

    @Test
    void onlySellersTakingOutsourcingProposeToOpenPublicRequests() throws Exception {
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));
        long designated = requestService.create(client.getId(), new CreateRequest("지정", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();

        propose(testUsers.create("plain@example.com", "회원"), requestId, 1_000_000L, "제안").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("판매자만 제안할 수 있습니다. 내 정보의 설정에서 판매자로 등록해 주세요."));
        propose(off, requestId, 1_000_000L, "제안").andExpect(status().isForbidden());
        propose(testUsers.createSeller("other@example.com", "정하은"), designated, 1_000_000L, "제안").andExpect(status().isNotFound());
        propose(seller, designated, 1_000_000L, "제안").andExpect(status().isConflict());
        propose(seller, requestId, 500L, "제안").andExpect(status().isBadRequest());
        propose(seller, requestId, 1_000_000L, " ").andExpect(status().isBadRequest());
        mvc.perform(post("/api/outsourcing/requests/" + requestId + "/proposals").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("price", 1_000_000, "message", "제안")))).andExpect(status().isUnauthorized());
        assertThat(proposals.count()).isZero();

        User sellerClient = testUsers.createSeller("seller-client@example.com", "판매자 의뢰인");
        long own = requestService.create(sellerClient.getId(), new CreateRequest("내 요청", "내용", Platform.WEB, null, null, null, null,
                null), List.of()).id();
        propose(sellerClient, own, 1_000_000L, "셀프 제안").andExpect(status().isForbidden());
    }

    @Test
    void choosingAProposalOpensAChatAndTheSameChoiceReturnsTheSameRoom() throws Exception {
        long first = proposed(seller);
        User other = testUsers.createSeller("other@example.com", "정하은");
        long second = proposed(other);

        long roomId = id(select(client, first).andExpect(status().isOk()), "$.data.roomId");
        select(client, first).andExpect(status().isOk()).andExpect(jsonPath("$.data.roomId").value(roomId))
                .andExpect(jsonPath("$.data.url").value("/chat/" + roomId));
        long otherRoom = id(select(client, second).andExpect(status().isOk()), "$.data.roomId");

        assertThat(otherRoom).isNotEqualTo(roomId);
        assertThat(proposals.findById(first).orElseThrow().getStatus()).isEqualTo(ProposalStatus.SELECTED);
        tx.executeWithoutResult(status -> {
            var room = rooms.findById(roomId).orElseThrow();
            assertThat(room.getClient().getId()).isEqualTo(client.getId());
            assertThat(room.getSeller().getId()).isEqualTo(seller.getId());
            assertThat(room.getRequest().getId()).isEqualTo(requestId);
        });
        assertThat(jdbc.queryForList("select body from message where room_id = ?", String.class, roomId))
                .containsExactly("김민준님이 '헬스장 출석 앱' 요청에서 박지훈님의 제안(₩4,500,000)을 골랐습니다.");
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'PROPOSAL_SELECTED' order by id",
                String.class)).startsWith(seller.getId() + " 김민준님이 '헬스장 출석 앱' 요청에서 제안을 골랐습니다. 채팅에서 견적을 보내 주세요. /chat/" + roomId);
        assertThat(requests.findById(requestId).orElseThrow().getStatus()).isEqualTo(RequestStatus.OPEN);
    }

    @Test
    void onlyTheClientChoosesAndNotFromAWithdrawnSellerOrAClosedRequest() throws Exception {
        long first = proposed(seller);
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        long fromLeaving = proposed(leaving);
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);

        select(seller, first).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("의뢰인만 제안을 고를 수 있습니다."));
        select(testUsers.create("outsider@example.com", "윤서준"), first).andExpect(status().isNotFound());
        select(client, fromLeaving).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("탈퇴한 회원의 제안은 고를 수 없습니다."));
        close(client, requestId).andExpect(status().isOk());
        select(client, first).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("마감된 요청입니다."));
        assertThat(rooms.count()).isZero();
    }

    @Test
    void choosingTheSameProposalAtTheSameMomentOpensOneRoom() throws Exception {
        long first = proposed(seller);

        List<Callable<Integer>> clicks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            clicks.add(() -> select(client, first).andReturn().getResponse().getStatus());
        }

        assertThat(Races.run(clicks)).containsOnly(200);
        assertThat(rooms.count()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from message", Long.class)).isEqualTo(1);
    }

    private String outcome(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return result.andReturn().getResponse().getStatus() + " " + JsonPath.read(body, "$.message");
    }

    /**
     * 다른 트랜잭션이 요청 행을 잠근 동안 calls를 시작하고, 잠깐 기다렸다가 whileLocked를 실행해 커밋한다.
     * 제안이 그 잠금을 기다렸다가 커밋된 상태를 보는지 확인한다. calls의 결과를 순서대로 돌려준다.
     */
    private List<String> whileTheRequestIsLocked(Consumer<OutsourcingRequest> whileLocked, List<Callable<String>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size() + 1);
        try {
            CountDownLatch locked = new CountDownLatch(1);
            Future<?> holder = pool.submit(() -> tx.executeWithoutResult(status -> {
                OutsourcingRequest request = requests.findWithLockById(requestId).orElseThrow();
                locked.countDown();
                try {
                    Thread.sleep(700);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                whileLocked.accept(request);
            }));
            assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
            List<Future<String>> futures = calls.stream().map(pool::submit).toList();
            holder.get(30, TimeUnit.SECONDS);
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private List<String> proposalNotifications() {
        return jdbc.queryForList("select message from notification where type = 'PROPOSAL_RECEIVED'", String.class);
    }

    @Test
    void aProposalThatWaitedWhileTheClientClosedTheRequestIsRefusedWithoutANotification() throws Exception {
        List<String> results = whileTheRequestIsLocked(OutsourcingRequest::close,
                List.of(() -> outcome(propose(seller, requestId, 4_500_000L, "늦은 제안"))));

        assertThat(results).containsExactly("409 모집 중인 공개 요청에만 제안할 수 있습니다.");
        assertThat(proposals.count()).isZero();
        assertThat(proposalNotifications()).isEmpty();
    }

    @Test
    void theSameSellerProposingTwiceAtOnceGetsTheAlreadyProposedMessage() throws Exception {
        List<String> results = whileTheRequestIsLocked(request -> { },
                List.of(() -> outcome(propose(seller, requestId, 4_500_000L, "첫 제안")),
                        () -> outcome(propose(seller, requestId, 4_000_000L, "두 번째 제안"))));

        assertThat(results).filteredOn(r -> r.startsWith("200")).hasSize(1);
        assertThat(results).filteredOn(r -> !r.startsWith("200")).containsExactly("409 이미 이 요청에 제안했습니다.");
        assertThat(proposals.count()).isEqualTo(1);
        assertThat(proposalNotifications()).hasSize(1);
    }

    @Test
    void aSellerWhoIsNoLongerActiveCannotProposeEvenWithOutsourcingLeftOn() throws Exception {
        User gone = testUsers.createSeller("gone@example.com", "떠난 판매자");
        tx.executeWithoutResult(status -> users.findById(gone.getId()).orElseThrow().withdraw(LocalDateTime.now(clock)));

        propose(gone, requestId, 1_000_000L, "제안").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("판매자만 제안할 수 있습니다. 내 정보의 설정에서 판매자로 등록해 주세요."));
        assertThat(proposals.count()).isZero();
        assertThat(proposalNotifications()).isEmpty();
    }

    @Test
    void theClientClosesTheRequestAndItLeavesTheBoard() throws Exception {
        close(seller, requestId).andExpect(status().isForbidden());
        close(testUsers.create("outsider@example.com", "윤서준"), requestId).andExpect(status().isForbidden());
        close(client, requestId).andExpect(status().isOk());
        close(client, requestId).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 마감된 요청입니다."));

        assertThat(requests.findById(requestId).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        propose(seller, requestId, 4_500_000L, "늦은 제안").andExpect(status().isConflict());
        assertThat(mvc.perform(get("/outsourcing")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("헬스장 출석 앱");

        long designated = requestService.create(client.getId(), new CreateRequest("지정", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).id();
        close(testUsers.create("stranger@example.com", "구경꾼"), designated).andExpect(status().isNotFound());
        close(seller, designated).andExpect(status().isForbidden());
    }
}
