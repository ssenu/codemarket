package kr.ac.mjc.codemarket.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;

class ApiRoutingExceptionHandlerTest extends IntegrationTestBase {

    @Test
    void unknownApiPathGetsApiResponse404() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(get("/api/nonexistent").with(user(testUsers.principal(user))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("요청한 주소를 찾을 수 없습니다."));
    }

    @Test
    void wrongMethodOnApiPathGetsApiResponse405() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        mvc.perform(post("/api/me/profile").with(user(testUsers.principal(user))).with(csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("지원하지 않는 요청 방식입니다."));
    }

    @Test
    void unknownPagePathKeepsBootErrorHandling() throws Exception {
        User user = testUsers.create("user@example.com", "회원");
        String body = mvc.perform(get("/no-such-page").with(user(testUsers.principal(user))))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("\"success\"");
    }
}
