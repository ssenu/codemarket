package kr.ac.mjc.codemarket.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;

/** 키(GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET)가 없으면 앱은 그대로 뜨고 구글 로그인만 꺼진다. 팀원·CI는 키가 없다. */
class GoogleLoginDisabledTest extends IntegrationTestBase {

    @Autowired
    private ApplicationContext context;

    @Test
    void noClientRegistrationWithoutKeys() {
        assertThat(context.getBeanNamesForType(ClientRegistrationRepository.class)).isEmpty();
    }

    @Test
    void loginAndJoinPagesHideGoogleButton() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/oauth2/authorization/google"))));
        mvc.perform(get("/join"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/oauth2/authorization/google"))));
    }

    @Test
    void authorizationUrlDoesNotGoToGoogle() throws Exception {
        String location = mvc.perform(get("/oauth2/authorization/google")).andReturn().getResponse().getHeader("Location");
        assertThat(location == null ? "" : location).doesNotContain("accounts.google.com");
    }
}
