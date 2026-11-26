package kr.ac.mjc.codemarket.common.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;

/** 모든 화면의 모델에 켜질 탭(navTab)이 들어간다. 로그인 여부로 /ai의 탭이 갈린다. */
class NavTabModelTest extends IntegrationTestBase {

    @Test
    void everyPageGetsTheTabForItsPath() throws Exception {
        User member = testUsers.create("member@example.com", "김민준");

        mvc.perform(get("/market")).andExpect(model().attribute("navTab", "market"));
        mvc.perform(get("/ai/estimate")).andExpect(model().attribute("navTab", "ai"));
        mvc.perform(get("/ai/estimate").with(user(testUsers.principal(member)))).andExpect(model().attribute("navTab", "outsourcing"));
        mvc.perform(get("/me").with(user(testUsers.principal(member)))).andExpect(model().attribute("navTab", "me"));
    }
}
