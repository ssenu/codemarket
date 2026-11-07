package kr.ac.mjc.codemarket.common.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;

/** 모든 화면이 쓰는 api.js와 style.css의 약속. */
class CommonAssetsTest extends IntegrationTestBase {

    @Test
    void apiScriptSendsCurrentPathToLogin() throws Exception {
        mvc.perform(get("/js/api.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"/login?next=\" + encodeURIComponent(location.pathname + location.search + location.hash)")));
    }

    /** .btn, .alert처럼 display를 정한 요소에도 hidden 속성이 듣게 한다. api.js의 오류 상자도 이 규칙으로 사라진다. */
    @Test
    void hiddenAttributeWinsOverComponentDisplay() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("[hidden] { display: none !important; }")));
    }
}
