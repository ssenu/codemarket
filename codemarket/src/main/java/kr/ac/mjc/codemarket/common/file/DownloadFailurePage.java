package kr.ac.mjc.codemarket.common.file;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.common.web.GlobalModelAdvice;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.ModelAndView;

/**
 * 다운로드 링크(상품 파일, 채팅·납품 파일)는 브라우저가 /api/ 주소를 그대로 여는 것이라, 실패를 JSON으로 주면 사용자가 날것의 응답을 본다.
 * 브라우저가 화면을 기대하는 요청(Accept에 text/html)이면 이유와 돌아갈 곳을 적은 화면을, 아니면 다른 API처럼 공통 JSON을 준다.
 * 상태 코드는 그대로 두고, 메시지는 서버가 정한 BusinessException 문장만 싣는다.
 * <p>
 * 예외 처리 메서드에는 @ModelAttribute가 돌지 않으므로 공통 레이아웃이 읽는 값(appName, currentUser, headerBadges)을 여기서 넣는다.
 */
@Component
public class DownloadFailurePage {

    private final GlobalModelAdvice layout;

    public DownloadFailurePage(GlobalModelAdvice layout) {
        this.layout = layout;
    }

    /** 주소 이동과 링크 클릭은 Accept에 text/html을 넣는다. api.js의 fetch는 application/json만 보낸다. */
    public static boolean wantsPage(HttpServletRequest request) {
        String accept = request.getHeader(HttpHeaders.ACCEPT);
        return accept != null && accept.contains(MediaType.TEXT_HTML_VALUE);
    }

    /** 화면(ModelAndView)이나 JSON(ResponseEntity)을 돌려준다. backUrl은 이 사이트의 경로다. */
    public Object respond(BusinessException failure, HttpServletRequest request, UserPrincipal principal, String backUrl, String backLabel) {
        if (!wantsPage(request)) {
            return ResponseEntity.status(failure.getStatusCode()).body(ApiResponse.fail(failure.getMessage()));
        }
        ModelAndView page = new ModelAndView("file/download-failed");
        page.setStatus(failure.getStatusCode());
        page.addObject("appName", layout.appName());
        page.addObject("currentUser", principal);
        page.addObject("headerBadges", layout.headerBadges(principal));
        page.addObject("message", failure.getMessage());
        page.addObject("backUrl", backUrl);
        page.addObject("backLabel", backLabel);
        return page;
    }
}
