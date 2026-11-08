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

    /** .tabs가 넘치는 부분을 자르므로 탭의 초점 테두리는 안쪽으로 그린다. 테마 버튼은 현재 상태를 aria-pressed로 알린다. */
    @Test
    void tabFocusRingStaysInsideAndThemeButtonsExposeTheirState() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(content().string(containsString(".tab:focus-visible { outline-offset: -2px; }")));
        mvc.perform(get("/js/app.js"))
                .andExpect(content().string(containsString("aria-pressed")));
    }
}
