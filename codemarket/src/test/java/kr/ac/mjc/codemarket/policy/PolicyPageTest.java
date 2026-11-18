package kr.ac.mjc.codemarket.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/** 정책 안내는 정해진 네 페이지만 공개로 보인다(스펙 8.1). */
class PolicyPageTest extends IntegrationTestBase {

    @Test
    void policiesArePublic() throws Exception {
        for (String name : new String[] {"terms", "privacy", "refund", "safe-trade"}) {
            String html = mvc.perform(get("/policies/" + name)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(html).contains("수업 과제용 초안입니다");
        }
    }

    @Test
    void unknownPolicyIsNotFound() throws Exception {
        mvc.perform(get("/policies/unknown")).andExpect(status().isNotFound());
    }
}
