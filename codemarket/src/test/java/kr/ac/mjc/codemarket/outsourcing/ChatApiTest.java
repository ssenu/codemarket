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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 채팅 메시지(스펙 7.5): 당사자만, 3초 폴링의 after, 결제 전 연락처 가림, 2,000자, 탈퇴한 상대, 읽은 위치. */
class ChatApiTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
    }

    private ResultActions send(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions say(User as, String text) throws Exception {
        return send(as, Map.of("body", text));
    }

    private ResultActions poll(User as, long after) throws Exception {
        return mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").param("after", String.valueOf(after))
                .with(user(testUsers.principal(as))));
    }

    private ResultActions read(User as, long lastMessageId) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", lastMessageId))));
    }

    private static long id(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.id")).longValue();
    }

    private ChatRoom room() {
        return rooms.findById(roomId).orElseThrow();
    }

    @Test
    void messagesSentAtTheSameMomentAreAllSavedWithoutDeadlock() throws Exception {
        for (int round = 0; round < 5; round++) {
            int senders = 8;
            List<Callable<Integer>> sends = new ArrayList<>();
            for (int i = 0; i < senders; i++) {
                User as = i % 2 == 0 ? client : seller;
                String text = "동시 " + round + "-" + i;
                sends.add(() -> say(as, text).andReturn().getResponse().getStatus());
            }
            long before = messages.count();

            List<Integer> statuses = Races.run(sends);

            assertThat(statuses).containsOnly(200);
            assertThat(messages.count() - before).isEqualTo(senders);
        }
    }

    @Test
    void partiesExchangeMessagesAndPollingReturnsOnlyNewOnes() throws Exception {
        long first = id(say(client, "안녕하세요. 요청서 보셨나요?").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("TEXT"))
                .andExpect(jsonPath("$.data.mine").value(true))
                .andExpect(jsonPath("$.data.masked").value(false))
                .andExpect(jsonPath("$.data.date").value("2026년 11월 16일 (월)"))
                .andExpect(jsonPath("$.data.time").value("오전 10:00")));

        poll(seller, 0).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].type").value("SYSTEM"))
                .andExpect(jsonPath("$.data[0].sender").doesNotExist())
                .andExpect(jsonPath("$.data[1].id").value(first))
                .andExpect(jsonPath("$.data[1].mine").value(false))
                .andExpect(jsonPath("$.data[1].sender").value("김민준"))
                .andExpect(jsonPath("$.data[1].body").value("안녕하세요. 요청서 보셨나요?"));

        long reply = id(say(seller, "네, 견적 드릴게요.").andExpect(status().isOk()));
        poll(client, first).andExpect(jsonPath("$.data.length()").value(1)).andExpect(jsonPath("$.data[0].id").value(reply));
        poll(client, reply).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void outsidersAndAdminsCannotSeeOrWriteToTheRoom() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");
        User admin = testUsers.createAdmin("admin@example.com", "운영자");
        long before = messages.count();

        for (User stranger : List.of(outsider, admin)) {
            poll(stranger, 0).andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("대화방을 찾을 수 없습니다."));
            say(stranger, "끼어들기").andExpect(status().isNotFound());
            read(stranger, 1).andExpect(status().isNotFound());
        }
        mvc.perform(get("/api/chat/rooms/" + roomId + "/messages")).andExpect(status().isUnauthorized());

        assertThat(messages.count()).isEqualTo(before);
    }

    @Test
    void contactDetailsAreMaskedBeforePaymentAndTheOriginalIsNotStored() throws Exception {
        say(client, "제 번호는 010-1234-5678이고 메일은 salon@gmail.com 입니다").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("제 번호는 ***이고 메일은 *** 입니다"))
                .andExpect(jsonPath("$.data.masked").value(true));

        assertThat(jdbc.queryForObject("select count(*) from message where body like '%5678%' or body like '%salon@%'", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from message where masked = true", Long.class)).isEqualTo(1);
    }

    @Test
    void nothingIsMaskedOnceTheRoomHasAPaidContract() throws Exception {
        outsourcing.paidContract(roomId);

        say(seller, "급한 일은 010-1234-5678로 전화 주세요").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value("급한 일은 010-1234-5678로 전화 주세요"))
                .andExpect(jsonPath("$.data.masked").value(false));
    }

    @Test
    void messagesAreAtMost2000CharactersAndNotBlank() throws Exception {
        say(client, "가".repeat(2001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("메시지는 2,000자까지 보낼 수 있습니다."));
        say(client, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("메시지를 입력해 주세요."));
        Map<String, Object> both = new HashMap<>();
        both.put("body", "파일도 같이");
        both.put("fileId", testProducts.productFile(client, "a.txt", "내용").getId());
        send(client, both).andExpect(status().isBadRequest());

        say(client, "가".repeat(2000)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from message where type = 'TEXT'", Long.class)).isEqualTo(1);
    }

    @Test
    void nobodyCanWriteToAMemberWhoHasWithdrawn() throws Exception {
        say(client, "마지막 인사").andExpect(status().isOk());
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        say(seller, "계세요?").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("탈퇴한 회원에게는 메시지를 보낼 수 없습니다."));
        poll(seller, 0).andExpect(status().isOk()).andExpect(jsonPath("$.data[1].sender").value("탈퇴한 회원"));
    }

    @Test
    void readPositionsMoveForwardOnlyAndStopAtTheLastMessage() throws Exception {
        long first = id(say(client, "첫 메시지"));
        long second = id(say(client, "두 번째"));
        assertThat(room().getClientLastReadId()).isEqualTo(second);
        assertThat(room().getSellerLastReadId()).isNull();

        read(seller, first).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(first);
        read(seller, 1).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(first);
        read(seller, second + 1000).andExpect(status().isOk());
        assertThat(room().getSellerLastReadId()).isEqualTo(second);
        assertThat(room().getClientLastReadId()).isEqualTo(second);
    }

    @Test
    void theFirstLoadReturnsTheLatest300MessagesOldestFirst() throws Exception {
        tx.executeWithoutResult(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            List<Message> many = new ArrayList<>();
            for (int i = 1; i <= 305; i++) {
                many.add(Message.text(room, room.getClient(), "메시지 " + i, false));
            }
            messages.saveAll(many);
        });

        poll(seller, 0).andExpect(jsonPath("$.data.length()").value(300))
                .andExpect(jsonPath("$.data[0].body").value("메시지 6"))
                .andExpect(jsonPath("$.data[299].body").value("메시지 305"));
    }
}
