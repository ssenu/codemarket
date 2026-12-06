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

    /**
     * 휴대폰에서 화면이 옆으로 밀리지 않게 하는 두 규칙.
     * 홈 검색 칸은 글자 크기를 키운 폰에서도 줄어들어 검색 버튼이 화면 밖으로 나가지 않는다.
     * 표 상자는 위치 기준이 되어, 표 안의 숨긴 글자(.visually-hidden, position: absolute)가 상자 밖으로 나가 페이지 폭을 늘리지 않는다.
     * 푸터 링크는 한 칸보다 길면 낱말 안에서 끊긴다.
     */
    @Test
    void narrowScreensDoNotScrollSideways() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(content().string(containsString(".hero-search input { flex: 1; min-width: 0;")))
                .andExpect(content().string(containsString(".table-wrap { position: relative; overflow-x: auto; }")))
                .andExpect(content().string(containsString(".footer li a { display: inline-block; padding: 6px 0; overflow-wrap: anywhere; }")));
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
