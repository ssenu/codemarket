package kr.ac.mjc.codemarket.common.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

class ApiExceptionHandlerTest {

    @RestController
    static class SampleController {
        record Body(@NotBlank(message = "이름을 입력해 주세요.") String name) {}

        @GetMapping("/conflict")
        void conflict() {
            throw BusinessException.conflict("이미 승인되었습니다.");
        }

        @GetMapping("/not-found")
        void notFound() {
            throw BusinessException.notFound("찾을 수 없습니다.");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("db password is secret");
        }

        @GetMapping("/needs-param")
        void needsParam(@RequestParam String q) {
        }

        @GetMapping("/gone")
        void gone() {
            throw new ResponseStatusException(HttpStatus.GONE);
        }

        @PostMapping("/valid")
        void valid(@Valid @RequestBody Body body) {
        }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SampleController())
            .setControllerAdvice(new ApiExceptionHandler())
            .build();

    @Test
    void businessExceptionKeepsStatusAndMessage() throws Exception {
        mvc.perform(get("/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("이미 승인되었습니다."));
        mvc.perform(get("/not-found")).andExpect(status().isNotFound());
    }

    @Test
    void validationFailureReturnsFirstMessage() throws Exception {
        mvc.perform(post("/valid").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("이름을 입력해 주세요."));
    }

    @Test
    void malformedJsonIsBadRequest() throws Exception {
        mvc.perform(post("/valid").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void unexpectedErrorHidesDetails() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
    }

    @Test
    void missingRequestParamIsBadRequest() throws Exception {
        mvc.perform(get("/needs-param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void unsupportedBodyContentTypeIs415() throws Exception {
        mvc.perform(post("/valid").contentType(MediaType.TEXT_PLAIN).content("hi"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void responseStatusExceptionKeepsItsStatus() throws Exception {
        mvc.perform(get("/gone"))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.success").value(false));
    }
}
