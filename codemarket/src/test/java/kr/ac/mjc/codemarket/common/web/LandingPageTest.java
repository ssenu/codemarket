package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.StringUtils;

/** 랜딩(/)과 홈(/home)의 주소와 이동. */
class LandingPageTest extends IntegrationTestBase {

    private String html(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void anonymousVisitorSeesTheLanding() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("landing/index"));
        assertThat(html(get("/")))
                .contains("소프트웨어를 사고, 맡기는<br>가장 안전한 방법")
                .contains("만들어진 프로그램은 바로 사고, 없으면 개발자에게 맡기세요. 대금은 결과를 확인하고 승인할 때마다 넘어갑니다.")
                .contains("<a href=\"/home\" class=\"btn btn-primary btn-lg\">둘러보기</a>")
                .contains("<a href=\"#safety\" class=\"btn btn-outline btn-lg\">안전한 이유 보기</a>");
    }

    @Test
    void signedInUserGoesStraightToHome() throws Exception {
        User member = testUsers.create("member@example.com", "회원");
        mvc.perform(get("/").with(user(testUsers.principal(member))))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/home"));
    }

    @Test
    void homeMovedToItsOwnPublicAddress() throws Exception {
        mvc.perform(get("/home")).andExpect(status().isOk()).andExpect(view().name("home/index"));
        assertThat(html(get("/home"))).contains("이번 주 인기 소프트웨어");
    }

    @Test
    void logosGoHomeAndOnlyVisitorsSeeTheIntroLink() throws Exception {
        assertThat(html(get("/home")))
                .contains("<a href=\"/home\" class=\"logo\">", "<a href=\"/home\" class=\"logo mb-8\">")
                .contains("<li><a href=\"/\">서비스 소개</a></li>");
        assertThat(html(get("/login"))).contains("<a href=\"/home\" class=\"logo\"");
        assertThat(html(get("/join"))).contains("<a href=\"/home\" class=\"logo\"");

        User member = testUsers.create("member@example.com", "회원");
        assertThat(html(get("/home").with(user(testUsers.principal(member))))).doesNotContain("서비스 소개");
    }

    @Test
    void logoutStillLandsOnTheLanding() throws Exception {
        User member = testUsers.create("member@example.com", "회원");
        mvc.perform(post("/logout").with(csrf()).with(user(testUsers.principal(member))))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void landingExplainsTheServiceAndLinksIntoIt() throws Exception {
        String page = html(get("/"));
        assertThat(page)
                .contains("/css/landing.css")
                .contains("사거나, 맡기거나, 먼저 알아보거나", "만들어진 프로그램 사기", "없는 프로그램 맡기기", "얼마 드는지 먼저 알아보기")
                .contains("<a href=\"/market\" class=\"landing-link\">마켓 보기", "<a href=\"/outsourcing\" class=\"landing-link\">외주 게시판 보기",
                        "<a href=\"/ai/estimate\" class=\"landing-link\">AI 견적 받기")
                .contains("id=\"safety\"", "이런 걱정, 이렇게 막습니다", "돈부터 보냈는데 연락이 끊기면?", "얼마가 적당한지 모르겠다면?",
                        "산 뒤에 버그가 나면?", "밖에서 거래하자고 하면?")
                .contains("파는 사람과 제작자에게도", "등급별로 팔기", "외주 받기", "산 사람 돕기", "정산 확인", "href=\"/login?next=/me%23settings\"")
                .contains("필요한 소프트웨어, 여기서 찾아보세요", "<a href=\"/join\" class=\"btn btn-outline btn-lg\">회원가입</a>");
        assertThat(StringUtils.countOccurrencesOf(page, "<a href=\"/home\" class=\"btn btn-primary btn-lg\">둘러보기</a>")).isEqualTo(2);
    }

    @Test
    void theChatLoopsByScriptWithoutAReplayButton() throws Exception {
        assertThat(html(get("/")))
                .contains("<script src=\"/js/landing.js\"></script>")
                .doesNotContain("data-landing-replay")
                .doesNotContain("다시 보기");
        mvc.perform(get("/js/landing.js")).andExpect(status().isOk());
    }

    @Test
    void theChatSceneIsDrawnInItsFinalStateAndMarkedAsAnExample() throws Exception {
        String page = html(get("/"));
        assertThat(page)
                .contains("data-landing-chat", "외주 채팅 예시: 요청부터 1단계 지급까지", ">예시<")
                .contains("매일 받는 주문 엑셀을 거래처별 파일로 나눠 주는 프로그램이 필요해요.", "가능해요. 견적 카드 보내 드릴게요.")
                .contains("900,000원 · 3주", "1. 요구사항 정리", "2. 기능 개발", "3. 테스트·납품", "수락함")
                .contains("계약서가 만들어졌어요", "900,000원 보관 중", "1단계 승인, 200,000원 지급");
        for (int step = 1; step <= 8; step++) {
            assertThat(page).contains("data-step=\"" + step + "\"");
        }
        assertThat(StringUtils.countOccurrencesOf(page, "data-step=")).isEqualTo(8);
        assertThat(StringUtils.countOccurrencesOf(page, "<main")).isEqualTo(1);
        assertThat(StringUtils.countOccurrencesOf(page, "<h1")).isEqualTo(1);
    }

    @Test
    void landingStylesAreServedToEveryone() throws Exception {
        mvc.perform(get("/css/landing.css")).andExpect(status().isOk());
    }
}
