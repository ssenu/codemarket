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
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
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

/** 견적과 계약서(스펙 7.5): 제작자만 보내고, 새 견적은 이전 것을 대체하며, 의뢰인이 수락하면 표준 약관을 채운 계약서(DRAFT)가 생긴다. */
class QuoteFlowTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository rooms;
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

    private static Map<String, Object> item(String title, long amount, String dueDate) {
        Map<String, Object> item = new HashMap<>();
        item.put("title", title);
        item.put("description", title + " 설명");
        item.put("amount", amount);
        item.put("dueDate", dueDate);
        return item;
    }

    private static Map<String, Object> quote(long total, List<Map<String, Object>> items) {
        Map<String, Object> body = new HashMap<>();
        body.put("total", total);
        body.put("revisionLimit", 2);
        body.put("deliverables", "앱 소스코드, 관리자 웹");
        body.put("milestones", items);
        return body;
    }

    private static Map<String, Object> twoSteps() {
        return quote(1_000_000, List.of(item("설계", 600_000, "2026-11-30"), item("개발", 400_000, null)));
    }

    private ResultActions send(User as, Map<String, Object> body) throws Exception {
        return mvc.perform(post("/api/chat/rooms/" + roomId + "/quotes").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private long sent(Map<String, Object> body) throws Exception {
        return id(send(seller, body).andExpect(status().isOk()), "$.data.id");
    }

    private ResultActions answer(User as, long quoteId, String action) throws Exception {
        return mvc.perform(post("/api/quotes/" + quoteId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions poll(User as) throws Exception {
        return mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))));
    }

    private static long id(ResultActions result, String path) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path)).longValue();
    }

    private QuoteStatus statusOf(long quoteId) {
        return quotes.findById(quoteId).orElseThrow().getStatus();
    }

    @Test
    void theSellersQuoteAppearsAsACardAndTheClientIsNotified() throws Exception {
        long quoteId = sent(twoSteps());

        poll(client).andExpect(jsonPath("$.data[1].type").value("QUOTE"))
                .andExpect(jsonPath("$.data[1].quote.id").value(quoteId))
                .andExpect(jsonPath("$.data[1].quote.total").value(1_000_000))
                .andExpect(jsonPath("$.data[1].quote.revisionLimit").value(2))
                .andExpect(jsonPath("$.data[1].quote.milestones[0].title").value("설계"))
                .andExpect(jsonPath("$.data[1].quote.milestones[0].dueDate").value("2026-11-30"))
                .andExpect(jsonPath("$.data[1].quote.milestones[1].amount").value(400_000))
                .andExpect(jsonPath("$.data[1].quote.statusLabel").value("검토 중"))
                .andExpect(jsonPath("$.data[1].quote.canRespond").value(true));
        poll(seller).andExpect(jsonPath("$.data[1].quote.canRespond").value(false)).andExpect(jsonPath("$.data[1].mine").value(true));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', type, ' ', message, ' ', link) from notification where type = 'QUOTE_RECEIVED'",
                String.class)).containsExactly(client.getId() + " QUOTE_RECEIVED 이서연님이 견적을 보냈습니다. (₩1,000,000) /chat/" + roomId);
    }

    @Test
    void aNewQuoteReplacesTheOneUnderReview() throws Exception {
        long first = sent(twoSteps());
        long second = sent(quote(900_000, List.of(item("한 번에", 900_000, null))));

        assertThat(statusOf(first)).isEqualTo(QuoteStatus.SUPERSEDED);
        assertThat(statusOf(second)).isEqualTo(QuoteStatus.SENT);
        answer(client, first, "accept").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("새 견적이 와서 이 견적은 더 쓸 수 없습니다. 최근 견적을 확인해 주세요."));
    }

    @Test
    void onlyTheRoomsSellerSendsQuotes() throws Exception {
        send(client, twoSteps()).andExpect(status().isForbidden());
        send(testUsers.createSeller("other@example.com", "박지훈"), twoSteps()).andExpect(status().isNotFound());
        assertThat(quotes.count()).isZero();
    }

    @Test
    void invalidQuotesAreRejected() throws Exception {
        List<Map<String, Object>> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(item("단계 " + i, 10_000, null));
        }
        Map<String, Object> noDeliverables = twoSteps();
        noDeliverables.put("deliverables", " ");
        Map<String, Object> tooManyRevisions = twoSteps();
        tooManyRevisions.put("revisionLimit", 11);

        send(seller, quote(1_000_000, List.of(item("설계", 600_000, null), item("개발", 300_000, null)))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤 금액의 합이 총액과 다릅니다."));
        send(seller, quote(1_000_000, List.of())).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤은 1~10개여야 합니다."));
        send(seller, quote(110_000, eleven)).andExpect(status().isBadRequest());
        send(seller, quote(1_000_000, List.of(item("설계", 1_000_000, "2026-11-15")))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("마일스톤 기한은 오늘이나 그 뒤로 골라 주세요."));
        send(seller, noDeliverables).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("납품물을 입력해 주세요."));
        send(seller, tooManyRevisions).andExpect(status().isBadRequest());
        assertThat(quotes.count()).isZero();
    }

    @Test
    void acceptingCreatesADraftContractFromTheStandardTerms() throws Exception {
        long quoteId = sent(twoSteps());

        ResultActions accepted = answer(client, quoteId, "accept").andExpect(status().isOk());
        long contractId = id(accepted, "$.data.contractId");
        accepted.andExpect(jsonPath("$.data.url").value("/contracts/" + contractId));

        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.ACCEPTED);
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findById(contractId).orElseThrow();
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.DRAFT);
            assertThat(contract.getTitle()).isEqualTo("미용실 예약 앱");
            assertThat(contract.getTotal()).isEqualTo(1_000_000);
            assertThat(contract.getRevisionLimit()).isEqualTo(2);
            assertThat(contract.getFeeRate()).isNull();
            assertThat(contract.getMilestones()).extracting(m -> m.getTitle() + " " + m.getAmount() + " " + m.getDueDate())
                    .containsExactly("설계 600000 2026-11-30", "개발 400000 null");
            assertThat(contract.getTermsSnapshot()).contains("계약명: 미용실 예약 앱", "의뢰인: 김민준", "제작자: 이서연",
                    "계약 금액: 1,000,000원", "납품물: 앱 소스코드, 관리자 웹", "단계마다 2회", "1. 설계 — ₩600,000 (기한 2026-11-30)",
                    "2. 개발 — ₩400,000", "수수료 10%", "Codemarket의 표준 외주 약관").doesNotContain("{{");
        });
        poll(client).andExpect(jsonPath("$.data[2].type").value("CONTRACT"))
                .andExpect(jsonPath("$.data[2].contract.statusLabel").value("서명 대기"))
                .andExpect(jsonPath("$.data[2].contract.url").value("/contracts/" + contractId))
                .andExpect(jsonPath("$.data[1].quote.statusLabel").value("수락됨"))
                .andExpect(jsonPath("$.data[1].quote.canRespond").value(false));
        assertThat(jdbc.queryForList("select concat(user_id, ' ', message, ' ', link) from notification where type = 'QUOTE_ACCEPTED'",
                String.class)).containsExactly(seller.getId() + " 김민준님이 견적을 수락했습니다. 계약서를 확인하고 동의해 주세요. /contracts/" + contractId);
    }

    @Test
    void onlyTheClientAnswersAQuoteAndOnlyOnce() throws Exception {
        long quoteId = sent(twoSteps());

        answer(seller, quoteId, "accept").andExpect(status().isForbidden());
        answer(testUsers.create("outsider@example.com", "윤서준"), quoteId, "accept").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("견적을 찾을 수 없습니다."));
        answer(client, quoteId, "accept").andExpect(status().isOk());
        answer(client, quoteId, "accept").andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이미 수락한 견적입니다."));
        answer(client, quoteId, "decline").andExpect(status().isConflict());
        assertThat(contracts.count()).isEqualTo(1);
    }

    @Test
    void decliningLeavesANoteAndTheSellerMayQuoteAgain() throws Exception {
        long quoteId = sent(twoSteps());

        answer(client, quoteId, "decline").andExpect(status().isOk());

        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.DECLINED);
        assertThat(jdbc.queryForList("select body from message where type = 'SYSTEM' order by id", String.class))
                .contains("김민준님이 견적을 거절했습니다.");
        sent(twoSteps());
        assertThat(contracts.count()).isZero();
    }

    @Test
    void aRoomHoldsOneUnfinishedContractAtATime() throws Exception {
        long contractId = id(answer(client, sent(twoSteps()), "accept"), "$.data.contractId");

        send(seller, twoSteps()).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("끝나지 않은 계약이 있어 새 견적을 보낼 수 없습니다. 계약을 마치거나 취소한 뒤 보내 주세요."));

        tx.executeWithoutResult(status -> contracts.findById(contractId).orElseThrow().cancel());
        long next = sent(twoSteps());
        answer(client, next, "accept").andExpect(status().isOk());
        assertThat(contracts.count()).isEqualTo(2);
    }

    @Test
    void quoteTextIsMaskedBeforePayment() throws Exception {
        Map<String, Object> body = quote(1_000_000, List.of(item("카톡 아이디 salonkim 상담", 1_000_000, null)));
        body.put("deliverables", "소스코드, 문의는 010-1234-5678");

        long quoteId = sent(body);

        assertThat(quotes.findById(quoteId).orElseThrow().getDeliverables()).isEqualTo("소스코드, 문의는 ***");
        poll(client).andExpect(jsonPath("$.data[1].quote.milestones[0].title").value("카톡 아이디 *** 상담"));
    }

    @Test
    void acceptingAndReplacingAtTheSameMomentLeaveOneConsistentResult() throws Exception {
        long first = sent(twoSteps());

        List<Callable<Integer>> race = List.of(
                () -> answer(client, first, "accept").andReturn().getResponse().getStatus(),
                () -> send(seller, twoSteps()).andReturn().getResponse().getStatus());
        List<Integer> statuses = Races.run(race);

        if (statuses.get(0) == 200) {
            assertThat(statuses.get(1)).isEqualTo(409);
            assertThat(statusOf(first)).isEqualTo(QuoteStatus.ACCEPTED);
            assertThat(contracts.count()).isEqualTo(1);
        } else {
            assertThat(statuses).containsExactly(409, 200);
            assertThat(statusOf(first)).isEqualTo(QuoteStatus.SUPERSEDED);
            assertThat(contracts.count()).isZero();
        }
    }

    @Test
    void theChatPageOffersTheQuoteFormToTheSellerUntilAContractIsOpen() throws Exception {
        String sellerView = page(seller);
        assertThat(sellerView).contains("data-modal-open=\"quote-modal\"", "id=\"quote-form\"", "id=\"quote-item-template\"", "/js/quote-form.js");
        assertThat(page(client)).doesNotContain("quote-modal", "/js/quote-form.js");

        answer(client, sent(twoSteps()), "accept").andExpect(status().isOk());

        assertThat(page(seller)).doesNotContain("quote-modal").contains("계약 보기");
    }

    private String page(User as) throws Exception {
        return mvc.perform(get("/chat/" + roomId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void noQuoteGoesToOrComesFromAMemberWhoHasWithdrawn() throws Exception {
        long quoteId = sent(twoSteps());
        withdrawals.withdraw(client.getId(), TestUsers.PASSWORD);

        send(seller, twoSteps()).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("탈퇴한 회원에게는 견적을 보낼 수 없습니다."));
        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.SENT);
    }

    @Test
    void aRoomWithoutARequestGetsTheSellersNameAsContractTitle() throws Exception {
        User other = testUsers.create("other@example.com", "박지훈");
        roomId = outsourcing.inquiryRoom(other, seller);
        long quoteId = sent(twoSteps());

        long contractId = id(answer(other, quoteId, "accept").andExpect(status().isOk()), "$.data.contractId");

        tx.executeWithoutResult(status -> assertThat(contracts.findById(contractId).orElseThrow().getTitle()).isEqualTo("이서연님과의 외주"));
    }

    @Test
    void aQuoteFromSomeoneOtherThanTheRoomsSellerCannotBeAccepted() throws Exception {
        User stranger = testUsers.createSeller("stranger@example.com", "최하은");
        long quoteId = tx.execute(status -> quotes.save(new kr.ac.mjc.codemarket.outsourcing.model.Quote(
                rooms.findById(roomId).orElseThrow(), stranger, 1_000_000, "[]", 2, "산출물")).getId());

        answer(client, quoteId, "accept").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이 대화의 제작자가 보낸 견적이 아닙니다."));
        assertThat(statusOf(quoteId)).isEqualTo(QuoteStatus.SENT);
        assertThat(contracts.count()).isZero();
    }

    @Test
    void aWithdrawnSellersQuoteCannotBeAccepted() throws Exception {
        long quoteId = sent(twoSteps());
        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);

        answer(client, quoteId, "accept").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("탈퇴한 제작자의 견적은 수락할 수 없습니다."));
        assertThat(contracts.count()).isZero();
    }
}
