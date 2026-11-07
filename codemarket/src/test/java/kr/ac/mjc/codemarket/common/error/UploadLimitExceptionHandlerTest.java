package kr.ac.mjc.codemarket.common.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@SpringJUnitWebConfig(UploadLimitExceptionHandlerTest.Config.class)
class UploadLimitExceptionHandlerTest {

    @RestController
    static class UploadController {
        @PostMapping("/upload")
        void upload() {
        }
    }

    @Configuration
    @EnableWebMvc
    static class Config {
        @Bean
        UploadController uploadController() {
            return new UploadController();
        }

        @Bean
        ApiExceptionHandler apiExceptionHandler() {
            return new ApiExceptionHandler();
        }

        @Bean
        UploadLimitExceptionHandler uploadLimitExceptionHandler() {
            return new UploadLimitExceptionHandler();
        }

        @Bean
        MultipartResolver multipartResolver() {
            return new MultipartResolver() {
                @Override
                public boolean isMultipart(HttpServletRequest request) {
                    return true;
                }

                @Override
                public MultipartHttpServletRequest resolveMultipart(HttpServletRequest request)
                        throws MultipartException {
                    if (request.getHeader("X-Bad") != null) {
                        throw new MultipartException("bad");
                    }
                    throw new MaxUploadSizeExceededException(1L);
                }

                @Override
                public void cleanupMultipart(MultipartHttpServletRequest request) {
                }
            };
        }
    }

    @Autowired
    WebApplicationContext context;

    @Test
    void oversizeUploadReturnsJsonMessageBeforeAnyHandlerIsResolved() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        // multipart() 빌더는 이미 파싱된 요청을 만들어 resolveMultipart를 건너뛰므로 일반 요청으로 보낸다.
        mvc.perform(post("/upload").contentType(MediaType.MULTIPART_FORM_DATA).content(new byte[1]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("파일이 너무 큽니다."));
    }

    @Test
    void malformedMultipartReturnsJsonBadRequestBeforeAnyHandlerIsResolved() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        mvc.perform(post("/upload").header("X-Bad", "1").contentType(MediaType.MULTIPART_FORM_DATA).content(new byte[1]))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("파일 업로드 요청이 올바르지 않습니다."));
    }
}
