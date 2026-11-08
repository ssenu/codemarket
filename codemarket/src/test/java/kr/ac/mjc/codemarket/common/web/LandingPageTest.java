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
}
