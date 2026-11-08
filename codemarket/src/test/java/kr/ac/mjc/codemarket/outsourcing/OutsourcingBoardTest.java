package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardQuery;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 게시판(O02)과 요청 상세: 공개 요청만, 조건과 정렬, 쪽 나누기. 제안 내용은 의뢰인과 그 제작자만, 나머지는 수만(스펙 7.5). */
class OutsourcingBoardTest extends IntegrationTestBase {

    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private AiEstimateRepository estimates;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private long request(String title, Platform platform, Long min, Long max, LocalDate due, Long target) {
        return requestService.create(client.getId(), new CreateRequest(title, title + " 요구사항입니다.", platform, min, max, due, target, null),
                List.of()).id();
    }

    private void propose(long requestId, User by, long price, String message) {
        tx.executeWithoutResult(status -> proposals.save(new Proposal(requests.findById(requestId).orElseThrow(), by, price, message)));
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theBoardListsOpenPublicRequestsNewestFirstWithProposalCounts() throws Exception {
        long older = request("엑셀 자동화", Platform.PC, 800_000L, 1_500_000L, LocalDate.of(2026, 11, 18), null);
        clock.advance(Duration.ofHours(2));
        long newer = request("학원 출결 웹앱", Platform.WEB, 2_000_000L, 3_500_000L, null, null);
        request("지정 요청", Platform.WEB, null, null, null, seller.getId());
        long closed = request("이미 끝난 외주", Platform.WEB, null, null, null, null);
        tx.executeWithoutResult(status -> requests.findById(closed).orElseThrow().close());
        propose(older, seller, 1_200_000, "비슷한 경험이 있습니다.");

        String html = page(get("/outsourcing"));

        assertThat(html).contains("모집 중 <b>2</b>건", "이 조건 <b>2</b>건", "href=\"/outsourcing/" + newer + "\"", "엑셀 자동화 요구사항입니다.",
                        "#i-coins", "<span>₩800,000 ~ ₩1,500,000</span>", "#i-send", "<span>제안 1</span>", "<span>제안 0</span>", "마감 임박", "#i-calendar", "<span>D-2</span>", "2시간 전", "방금 전", "/css/outsourcing.css",
                        "href=\"/outsourcing/new\"")
                .doesNotContain("지정 요청</div>", "이미 끝난 외주", "비슷한 경험이 있습니다.");
        assertThat(html.indexOf("학원 출결 웹앱")).isLessThan(html.indexOf("엑셀 자동화"));
    }

    @Test
    void filtersAndSortingNarrowTheBoard() throws Exception {
        request("작은 웹", Platform.WEB, 300_000L, 900_000L, LocalDate.of(2026, 12, 31), null);
        request("중간 앱", Platform.MOBILE, 2_000_000L, 4_000_000L, LocalDate.of(2026, 12, 1), null);
        request("큰 웹", Platform.WEB, 5_000_000L, 9_000_000L, null, null);
        long closed = request("마감된 웹", Platform.WEB, 1_000_000L, 2_000_000L, null, null);
        tx.executeWithoutResult(status -> requests.findById(closed).orElseThrow().close());

        assertThat(page(get("/outsourcing").param("platform", "WEB"))).contains("작은 웹", "큰 웹").doesNotContain("중간 앱", "마감된 웹");
        assertThat(page(get("/outsourcing").param("budget", "under1m"))).contains("작은 웹").doesNotContain("중간 앱", "큰 웹");
        assertThat(page(get("/outsourcing").param("budget", "1m-5m"))).contains("중간 앱").doesNotContain("작은 웹", "큰 웹");
        assertThat(page(get("/outsourcing").param("status", "all").param("platform", "WEB"))).contains("마감된 웹", "작은 웹");

        String byBudget = page(get("/outsourcing").param("sort", "budget"));
        assertThat(byBudget.indexOf("큰 웹")).isLessThan(byBudget.indexOf("중간 앱"));
        assertThat(byBudget.indexOf("중간 앱")).isLessThan(byBudget.indexOf("작은 웹"));
        String byDue = page(get("/outsourcing").param("sort", "due"));
        assertThat(byDue.indexOf("중간 앱")).isLessThan(byDue.indexOf("작은 웹"));
        assertThat(byDue.indexOf("작은 웹")).isLessThan(byDue.indexOf("큰 웹"));
    }

    /** 예산 범위는 최대 예산으로, 최소만 적은 요청("₩X 이상")은 그 최소로 나눈다. 경계값은 범위에 들고, "협의"는 "전체"에서만 보인다. */
    @Test
    void budgetRangesUseTheMaximumOrTheMinimumWhenOnlyAMinimumIsGiven() throws Exception {
        request("최대999999", Platform.WEB, 500_000L, 999_999L, null, null);
        request("최대1000000", Platform.WEB, null, 1_000_000L, null, null);
        request("최대5000000", Platform.WEB, 2_000_000L, 5_000_000L, null, null);
        request("최대5000001", Platform.WEB, null, 5_000_001L, null, null);
        request("최소300000만", Platform.WEB, 300_000L, null, null, null);
        request("최소6000000만", Platform.WEB, 6_000_000L, null, null, null);
        request("최소1000000만", Platform.WEB, 1_000_000L, null, null, null);
        request("예산협의", Platform.WEB, null, null, null, null);

        assertThat(page(get("/outsourcing").param("budget", "under1m"))).contains("최대999999", "최소300000만")
                .doesNotContain("최대1000000", "최대5000000", "최대5000001", "최소6000000만", "최소1000000만", "예산협의");
        assertThat(page(get("/outsourcing").param("budget", "1m-5m"))).contains("최대1000000", "최대5000000", "최소1000000만")
                .doesNotContain("최대999999", "최대5000001", "최소300000만", "최소6000000만", "예산협의");
        assertThat(page(get("/outsourcing").param("budget", "over5m"))).contains("최대5000001", "최소6000000만")
                .doesNotContain("최대999999", "최대1000000", "최대5000000", "최소300000만", "최소1000000만", "예산협의");
        assertThat(page(get("/outsourcing"))).contains("예산협의", "이 조건 <b>8</b>건");

        String byBudget = page(get("/outsourcing").param("sort", "budget"));
        List<String> expected = List.of("최소6000000만", "최대5000001", "최대5000000", "최소1000000만", "최대1000000", "최대999999", "최소300000만",
                "예산협의");
        for (int i = 1; i < expected.size(); i++) {
            assertThat(byBudget.indexOf(expected.get(i - 1))).as(expected.get(i - 1) + " before " + expected.get(i))
                    .isLessThan(byBudget.indexOf(expected.get(i)));
        }
    }

    @Test
    void theBoardIsSplitIntoPagesOfTwenty() throws Exception {
        for (int i = 1; i <= 21; i++) {
            request("요청 " + String.format("%02d", i), Platform.WEB, null, null, null, null);
        }

        String first = page(get("/outsourcing"));
        String second = page(get("/outsourcing").param("page", "2"));

        assertThat(first).contains("요청 21", "요청 02", "href=\"/outsourcing?page=2\"").doesNotContain("요청 01<");
        assertThat(second).contains("요청 01").doesNotContain("요청 02<");
    }

    @Test
    void proposalsAreShownOnlyToTheClientAndToTheSellerWhoSentThem() throws Exception {
        long id = request("헬스장 출석 앱", Platform.MOBILE, 4_000_000L, 6_000_000L, null, null);
        User other = testUsers.createSeller("other@example.com", "정하은");
        propose(id, seller, 4_500_000, "8주 안에 끝낼 수 있습니다.");
        propose(id, other, 5_000_000, "운영 경험이 많습니다.");

        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client)))))
                .contains("받은 제안 2", "8주 안에 끝낼 수 있습니다.", "운영 경험이 많습니다.", "data-select-proposal", "data-close-request",
                        "₩4,500,000", "/js/request-detail.js");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(seller)))))
                .contains("내 제안", "8주 안에 끝낼 수 있습니다.", "검토 중", "제안 2건")
                .doesNotContain("운영 경험이 많습니다.", "data-select-proposal", "id=\"proposal-form\"");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.createSeller("third@example.com", "최도윤"))))))
                .contains("id=\"proposal-form\"", "제안 2건").doesNotContain("8주 안에", "운영 경험");
        assertThat(page(get("/outsourcing/" + id))).contains("헬스장 출석 앱 요구사항입니다.", "제안 2건", "로그인하고 제안하기")
                .doesNotContain("8주 안에", "운영 경험", "data-close-request");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.create("plain@example.com", "회원"))))))
                .contains("판매자로 등록하면 제안할 수 있어요.");
    }

    /** AI 견적을 붙인 공개 요청과 지정 요청(박지훈에게). 견적 범위는 ₩5,700,000 ~ ₩10,100,000, 예산은 ₩4,000,000 ~ ₩6,000,000. */
    private long[] requestsWithAiEstimate() {
        long estimateId = estimates.save(new AiEstimate(client, "hash", "헬스장 출석 앱", "MOBILE", "{}", 5_700_000, 10_100_000, 6, 10)).getId();
        long open = requestService.create(client.getId(), new CreateRequest("헬스장 출석 앱", "회원 출석을 앱으로 체크합니다.", Platform.MOBILE,
                4_000_000L, 6_000_000L, null, null, estimateId), List.of()).id();
        long designated = requestService.create(client.getId(), new CreateRequest("지정 출석 앱", "회원 출석을 앱으로 체크합니다.", Platform.MOBILE,
                4_000_000L, 6_000_000L, null, seller.getId(), estimateId), List.of()).id();
        return new long[] {estimateId, open, designated};
    }

    @Test
    void theClientSeesTheAttachedAiEstimateWithALinkBackToIt() throws Exception {
        long[] ids = requestsWithAiEstimate();

        for (long id : new long[] {ids[1], ids[2]}) {
            assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client))))).contains("AI 예상 견적",
                    "₩5,700,000 ~ ₩10,100,000", "href=\"/ai/estimate?result=" + ids[0] + "\"", "견적 다시 보기", "₩4,000,000 ~ ₩6,000,000");
        }
    }

    @Test
    void aGuestMadeEstimateShowsItsRangeButNoLinkBack() throws Exception {
        long estimateId = estimates.save(new AiEstimate(null, "hash2", "손님 견적", "MOBILE", "{}", 5_700_000, 10_100_000, 6, 10)).getId();
        long id = requestService.create(client.getId(), new CreateRequest("손님 견적 요청", "회원 출석을 앱으로 체크합니다.", Platform.MOBILE,
                4_000_000L, 6_000_000L, null, null, estimateId), List.of(estimateId)).id();

        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client)))))
                .contains("AI 예상 견적", "₩5,700,000 ~ ₩10,100,000")
                .doesNotContain("/ai/estimate?result=", "견적 다시 보기");
    }

    @Test
    void nobodyButTheClientSeesTheAttachedAiEstimate() throws Exception {
        long[] ids = requestsWithAiEstimate();
        List<MockHttpServletRequestBuilder> others = List.of(get("/outsourcing/" + ids[1]),
                get("/outsourcing/" + ids[1]).with(user(testUsers.principal(testUsers.create("plain@example.com", "회원")))),
                get("/outsourcing/" + ids[1]).with(user(testUsers.principal(seller))),
                get("/outsourcing/" + ids[2]).with(user(testUsers.principal(seller))));

        for (MockHttpServletRequestBuilder other : others) {
            assertThat(page(other)).contains("₩4,000,000 ~ ₩6,000,000")
                    .doesNotContain("AI 예상 견적", "5,700,000", "10,100,000", "/ai/estimate?result=", "견적 다시 보기");
        }
    }

    @Test
    void aDesignatedRequestIsVisibleToItsPartiesOnly() throws Exception {
        long id = request("지정 외주", Platform.WEB, null, null, null, seller.getId());

        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(seller))))).contains("지정 외주 요구사항입니다.", "지정 요청", "#i-chat", "</svg> 채팅</a>");
        assertThat(page(get("/outsourcing/" + id).with(user(testUsers.principal(client))))).contains("받는 제작자 박지훈", "data-close-request");
        mvc.perform(get("/outsourcing/" + id).with(user(testUsers.principal(testUsers.create("outsider@example.com", "윤서준")))))
                .andExpect(status().isNotFound());
        mvc.perform(get("/outsourcing/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void boardFiltersBecomeASheetWithCountedToggleCloseAndSubmit() throws Exception {
        String html = page(get("/outsourcing").param("platform", "WEB").param("platform", "PC").param("budget", "under1m"));

        assertThat(html).contains("data-sheet-toggle=\"board-filters\"", "aria-controls=\"board-filters\"", "aria-expanded=\"false\"",
                "조건<span class=\"filter-count\">3</span>", "class=\"sheet-head\"", "aria-label=\"닫기\"", "class=\"sheet-foot\"", "결과 보기");
        assertThat(page(get("/outsourcing"))).doesNotContain("filter-count");
    }

    /** 조건 버튼의 개수: 플랫폼 + 예산 + 마감 요청 포함(status=all). 정렬은 세지 않는다. */
    @Test
    void filterCountCountsPlatformBudgetAndClosedButNotSort() {
        assertThat(BoardQuery.from(null, null, null, null, null).filterCount()).isZero();
        assertThat(BoardQuery.from(null, null, null, "budget", null).filterCount()).isZero();
        assertThat(BoardQuery.from(null, null, "all", null, null).filterCount()).isEqualTo(1);
        assertThat(BoardQuery.from(List.of("WEB", "MOBILE"), null, "all", null, null).filterCount()).isEqualTo(3);
    }
}
