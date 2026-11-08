package kr.ac.mjc.codemarket.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 화면은 공통 레이아웃의 링크로 /images/favicon.svg를 쓴다. 레이아웃이 없는 응답(파일, 다른 서버의 오류 화면 등)에서
 * 브라우저가 관례대로 /favicon.ico를 찾으면 같은 그림으로 보낸다. 없으면 404가 콘솔에 남는다.
 */
@Controller
public class FaviconController {

    @GetMapping("/favicon.ico")
    public String favicon() {
        return "redirect:/images/favicon.svg";
    }
}
