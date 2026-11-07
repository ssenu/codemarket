package kr.ac.mjc.codemarket.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiCallGuard;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.ResultActions;

/** AI를 부른 뒤 저장이 실패해도 그 호출은 저장되지 않은 호출로 센다(요금은 나갔다). */
class AiEstimateSaveFailureTest extends IntegrationTestBase {

    @MockitoSpyBean
    private AiEstimateRepository estimates;
    @Autowired
    private AiCallGuard guard;

    private ResultActions guest(String input) throws Exception {
        return mvc.perform(post("/api/ai/estimates").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("input", input, "platform", "WEB"))));
    }

    @Test
    void aSaveFailureAfterAPaidCallIsCountedAsUnsavedAndRethrown() throws Exception {
        doThrow(new IllegalStateException("저장 실패")).when(estimates).save(any(AiEstimate.class));
        for (int i = 0; i < 3; i++) {
            guest("쇼핑몰 " + i).andExpect(status().isInternalServerError());
        }
        reset(estimates);

        guest("이제 저장은 되지만").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(AiCallGuard.TOO_MANY_UNSAVED));
        assertThat(ai.calls()).hasSize(3);
        assertThat(guard.callsToday()).isEqualTo(3);
        assertThat(estimates.count()).isZero();
    }
}
