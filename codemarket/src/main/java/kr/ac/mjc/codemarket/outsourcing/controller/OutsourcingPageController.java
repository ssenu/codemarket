package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.RequestFormService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 외주 화면(O02). /outsourcing/new는 회원만 연다(SecurityConfig). sellerId가 있으면 그 제작자에게 보내는 지정 요청서,
 * estimateId가 있으면 AI 견적의 설명과 금액을 미리 채운 요청서다.
 */
@Controller
public class OutsourcingPageController {

    private final RequestFormService forms;

    public OutsourcingPageController(RequestFormService forms) {
        this.forms = forms;
    }

    @GetMapping("/outsourcing/new")
    public String newRequest(@RequestParam(required = false) Long sellerId, @RequestParam(required = false) Long estimateId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        model.addAttribute("form", forms.form(principal.getId(), sellerId, estimateId, AiSessionEstimates.ids(http.getSession(false))));
        return "outsourcing/request-form";
    }
}
