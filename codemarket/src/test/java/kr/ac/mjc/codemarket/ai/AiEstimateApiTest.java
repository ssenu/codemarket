package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis;
import kr.ac.mjc.codemarket.ai.service.AiCallGuard;
import kr.ac.mjc.codemarket.common.security.Hashes;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.support.FakeAiEstimator;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** POST /api/ai/estimates: 저장, 하루 횟수, 관련 없는 설명과 거절, 실패 시 고정 예시, 동시 요청과 반복 호출 제한. */
class AiEstimateApiTest extends IntegrationTestBase {

    private static final String GUEST_IP_HASH = Hashes.sha256Hex("test-salt" + "127.0.0.1");

    @Autowired
    private AiEstimateRepository estimates;
    @Autowired
    private JsonMapper jsonMapper;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private AiCallGuard guard;

    private static Map<String, Object> body(String input, Platform platform) {
        Map<String, Object> body = new HashMap<>();
        body.put("input", input);
        body.put("platform", platform == null ? null : platform.name());
        return body;
    }

    private MockHttpServletRequestBuilder estimate(Map<String, Object> body) {
        return post("/api/ai/estimates").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json(body));
    }

    private ResultActions guest(String input) throws Exception {
        return mvc.perform(estimate(body(input, Platform.WEB)));
    }

    private ResultActions guestFrom(String remoteAddr, String input) throws Exception {
        return mvc.perform(estimate(body(input, Platform.WEB)).with(request -> {
            request.setRemoteAddr(remoteAddr);
            return request;
        }));
    }

    private ResultActions member(User member, String input) throws Exception {
        return mvc.perform(estimate(body(input, Platform.WEB)).with(user(testUsers.principal(member))));
    }

    private static String message(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), "$.message");
    }

    @Test
    void guestEstimateIsCalculatedOnTheServerSavedWithTheIpHashAndRememberedInTheSession() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MockHttpServletResponse response = mvc.perform(estimate(body("  쇼핑몰을 만들고 싶어요  ", Platform.WEB)).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("SAVED"))
                .andReturn().getResponse();
        long id = ((Number) JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), "$.data.id")).longValue();

        assertThat((String) JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), "$.data.url"))
                .isEqualTo("/ai/estimate?result=" + id);
        assertThat(AiSessionEstimates.ids(session)).containsExactly(id);
        assertThat(ai.calls()).containsExactly(new FakeAiEstimator.Call("쇼핑몰을 만들고 싶어요", Platform.WEB));
        tx.executeWithoutResult(status -> {
            AiEstimate saved = estimates.findById(id).orElseThrow();
            assertThat(saved.getUser()).isNull();
            assertThat(saved.getIpHash()).isEqualTo(GUEST_IP_HASH);
            assertThat(saved.getInput()).isEqualTo("쇼핑몰을 만들고 싶어요");
            assertThat(saved.getPlatform()).isEqualTo("WEB");
            assertThat(saved.getMinPrice()).isEqualTo(5_700_000);
            assertThat(saved.getMaxPrice()).isEqualTo(10_100_000);
            assertThat(saved.getMinWeeks()).isEqualTo(4);
            assertThat(saved.getMaxWeeks()).isEqualTo(7);
            JsonNode result = jsonMapper.readTree(saved.getResult());
            assertThat(result.path("features")).hasSize(5);
            assertThat(result.path("features").get(0).path("difficulty").asString()).isEqualTo("HIGH");
            assertThat(result.path("category").asString()).isEqualTo("WEB_TEMPLATE");
            assertThat(result.path("tags").toString()).contains("Next.js", "MySQL");
        });
    }

    @Test
    void memberEstimateBelongsToTheMemberAndOpensAtItsOwnAddress() throws Exception {
        User member = testUsers.create("buyer@example.com", "김민준");

        MockHttpServletResponse response = mvc.perform(estimate(body("예약 앱", null)).with(user(testUsers.principal(member))))
                .andExpect(status().isOk())
                .andReturn().getResponse();
        long id = ((Number) JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), "$.data.id")).longValue();

        assertThat((String) JsonPath.read(response.getContentAsString(StandardCharsets.UTF_8), "$.data.url"))
                .isEqualTo("/ai/estimate/" + id);
        assertThat(ai.calls()).containsExactly(new FakeAiEstimator.Call("예약 앱", null));
        tx.executeWithoutResult(status -> {
            AiEstimate saved = estimates.findById(id).orElseThrow();
            assertThat(saved.getUser().getId()).isEqualTo(member.getId());
            assertThat(saved.getPlatform()).isNull();
        });
    }

    @Test
    void guestsGetThreeEstimatesADayCountedFromSavedRowsByIp() throws Exception {
        for (int i = 0; i < 3; i++) {
            guest("쇼핑몰 " + i).andExpect(status().isOk());
        }
        MockHttpServletResponse limited = guest("네 번째").andExpect(status().isTooManyRequests()).andReturn().getResponse();

        assertThat(message(limited)).contains("하루 3회", "로그인하면 하루 20회");
        assertThat(ai.calls()).hasSize(3);
        User member = testUsers.create("buyer@example.com", "김민준");
        member(member, "회원은 따로 센다").andExpect(status().isOk());

        clock.advance(Duration.ofDays(1));
        guest("다음 날").andExpect(status().isOk());
    }

    @Test
    void membersGetTwentyADayAndYesterdayDoesNotCount() throws Exception {
        User member = testUsers.create("buyer@example.com", "김민준");
        clock.advance(Duration.ofDays(-1));
        for (int i = 0; i < 20; i++) {
            estimates.save(new AiEstimate(member, GUEST_IP_HASH, "어제 " + i, "WEB", "{}", 100_000, 200_000, 1, 1));
        }
        clock.reset();
        for (int i = 0; i < 19; i++) {
            estimates.save(new AiEstimate(member, GUEST_IP_HASH, "오늘 " + i, "WEB", "{}", 100_000, 200_000, 1, 1));
        }

        member(member, "스무 번째").andExpect(status().isOk());
        MockHttpServletResponse limited = member(member, "스물한 번째").andExpect(status().isTooManyRequests()).andReturn().getResponse();

        assertThat(message(limited)).contains("하루 20회");
        assertThat(ai.calls()).hasSize(1);
        guest("비회원은 따로").andExpect(status().isOk());
    }

    @Test
    void irrelevantAndRefusedAnswersShowANoticeAndAreNotSavedOrCounted() throws Exception {
        ai.answer(AiAnalysis.notRelevant("요리법은 소프트웨어 견적 대상이 아닙니다."));
        guest("김치찌개 끓이는 법").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("REJECTED"))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.url").doesNotExist())
                .andExpect(jsonPath("$.data.notice").value("견적을 낼 수 있는 설명이 아니에요. 요리법은 소프트웨어 견적 대상이 아닙니다."));
        ai.answer(AiAnalysis.refused());
        guest("거절될 설명").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.outcome").value("REFUSED"))
                .andExpect(jsonPath("$.data.notice").value(org.hamcrest.Matchers.startsWith("이 설명으로는 견적을 낼 수 없어요.")));

        assertThat(estimates.count()).isZero();
        ai.answer(FakeAiEstimator.shop());
        for (int i = 0; i < 3; i++) {
            guest("쇼핑몰 " + i).andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAVED"));
        }
    }

    @Test
    void whenTheAiIsUnavailableTheFixedSampleIsShownWithoutSavingOrCounting() throws Exception {
        ai.failNotConfigured();
        for (int i = 0; i < 5; i++) {
            guest("쇼핑몰 " + i).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.outcome").value("SAMPLE"))
                    .andExpect(jsonPath("$.data.url").value("/ai/estimate?sample"));
        }
        ai.answer(AiAnalysis.estimated(List.of(), List.of(), null, List.of()));
        guest("기능이 하나도 없는 답").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAMPLE"));

        assertThat(estimates.count()).isZero();
        ai.answer(FakeAiEstimator.shop());
        guest("이제 된다").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAVED"));
    }

    @Test
    void inputIsRequiredAtMost2000CharactersAndPlatformMustBeKnown() throws Exception {
        MockHttpServletResponse blank = mvc.perform(estimate(body("   ", Platform.WEB)))
                .andExpect(status().isBadRequest()).andReturn().getResponse();
        MockHttpServletResponse tooLong = mvc.perform(estimate(body("가".repeat(2_001), Platform.WEB)))
                .andExpect(status().isBadRequest()).andReturn().getResponse();
        Map<String, Object> unknownPlatform = body("쇼핑몰", null);
        unknownPlatform.put("platform", "TV");
        mvc.perform(estimate(unknownPlatform)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/ai/estimates").contentType(MediaType.APPLICATION_JSON).content(json(body("쇼핑몰", null))))
                .andExpect(status().isForbidden());

        assertThat(message(blank)).isEqualTo("만들고 싶은 프로그램을 설명해 주세요.");
        assertThat(message(tooLong)).isEqualTo("설명은 2,000자까지 쓸 수 있습니다.");
        assertThat(ai.calls()).isEmpty();
        mvc.perform(estimate(body("가".repeat(2_000), Platform.PC))).andExpect(status().isOk());
    }

    @Test
    void onePersonCanRunOneEstimateAtATime() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ai.hold(entered, release);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> first = pool.submit(() -> guest("첫 번째").andReturn().getResponse().getStatus());
            assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();

            MockHttpServletResponse second = guest("두 번째").andExpect(status().isTooManyRequests()).andReturn().getResponse();
            assertThat(message(second)).isEqualTo(AiCallGuard.BUSY);

            release.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            release.countDown();
            pool.shutdownNow();
        }
        guest("끝난 뒤").andExpect(status().isOk());
        assertThat(estimates.count()).isEqualTo(2);
    }

    @Test
    void unsavedAnswersThatCostACallAreCappedAtTheDailyLimit() throws Exception {
        ai.answer(AiAnalysis.notRelevant("관련 없음"));
        guest("관련 없는 글 1").andExpect(status().isOk());
        guest("관련 없는 글 2").andExpect(status().isOk());
        ai.failCall();
        guest("보낸 뒤 실패").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAMPLE"));

        ai.answer(FakeAiEstimator.shop());
        MockHttpServletResponse capped = guest("이제 제대로 된 설명").andExpect(status().isTooManyRequests()).andReturn().getResponse();

        assertThat(message(capped)).isEqualTo(AiCallGuard.TOO_MANY_UNSAVED);
        assertThat(ai.calls()).hasSize(3);
        assertThat(estimates.count()).isZero();
        clock.advance(Duration.ofDays(1));
        guest("다음 날").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAVED"));
    }

    @Test
    void ipv6GuestsShareOneBudgetPerSlash64WhileIpv4AndMappedAddressesStayPerAddress() throws Exception {
        guestFrom("2001:db8:1:2::1", "하나").andExpect(status().isOk());
        guestFrom("2001:db8:1:2:aaaa:bbbb:cccc:dddd", "둘").andExpect(status().isOk());
        guestFrom("2001:0DB8:0001:0002:0:0:0:9%eth0", "셋").andExpect(status().isOk());
        MockHttpServletResponse limited = guestFrom("2001:db8:1:2::77", "넷").andExpect(status().isTooManyRequests())
                .andReturn().getResponse();
        guestFrom("2001:db8:1:3::1", "다른 대역").andExpect(status().isOk());

        assertThat(message(limited)).contains("하루 3회");
        for (int i = 0; i < 3; i++) {
            guestFrom("::ffff:10.0.0.1", "mapped " + i).andExpect(status().isOk());
        }
        guestFrom("10.0.0.1", "같은 주소").andExpect(status().isTooManyRequests());
        guestFrom("10.0.0.2", "다른 주소").andExpect(status().isOk());
        guestFrom("::ffff:10.0.0.3", "다른 mapped").andExpect(status().isOk());
    }

    @Test
    void everyCallThatReachedTheAiCountsTowardTheSiteTotalButTheFixedSampleDoesNot() throws Exception {
        ai.failNotConfigured();
        guest("키 없음").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAMPLE"));
        assertThat(guard.callsToday()).isZero();

        ai.failCall();
        guest("보낸 뒤 실패").andExpect(status().isOk());
        ai.answer(AiAnalysis.notRelevant("관련 없음"));
        guest("관련 없음").andExpect(status().isOk());
        ai.answer(FakeAiEstimator.shop());
        member(testUsers.create("buyer@example.com", "김민준"), "정상").andExpect(status().isOk());

        assertThat(guard.callsToday()).isEqualTo(3);
    }

    @Test
    void refusedAndFeaturelessAnswersCountTowardTheUnsavedCapToo() throws Exception {
        ai.answer(AiAnalysis.refused());
        guest("거절될 설명").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("REFUSED"));
        ai.answer(AiAnalysis.estimated(List.of(), List.of(), null, List.of()));
        guest("기능 없는 답 1").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAMPLE"));
        guest("기능 없는 답 2").andExpect(status().isOk()).andExpect(jsonPath("$.data.outcome").value("SAMPLE"));

        ai.answer(FakeAiEstimator.shop());
        MockHttpServletResponse capped = guest("이제 제대로 된 설명").andExpect(status().isTooManyRequests()).andReturn().getResponse();

        assertThat(message(capped)).isEqualTo(AiCallGuard.TOO_MANY_UNSAVED);
        assertThat(ai.calls()).hasSize(3);
        assertThat(estimates.count()).isZero();
    }
}
