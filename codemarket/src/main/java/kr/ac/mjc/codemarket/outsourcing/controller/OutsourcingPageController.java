package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardQuery;
import kr.ac.mjc.codemarket.outsourcing.service.BoardQueryService;
import kr.ac.mjc.codemarket.outsourcing.service.RequestFormService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 외주 화면(O02, 요청 상세). /outsourcing과 /outsourcing/{id}는 누구나 열고(SecurityConfig), /outsourcing/new는 회원만 연다.
 * 요청서는 sellerId가 있으면 그 제작자에게 보내는 지정 요청서, estimateId가 있으면 AI 견적의 설명과 금액을 미리 채운 요청서다.
 */
@Controller
public class OutsourcingPageController {

    private final RequestFormService forms;
    private final BoardQueryService board;

    public OutsourcingPageController(RequestFormService forms, BoardQueryService board) {
        this.forms = forms;
        this.board = board;
    }

    @GetMapping("/outsourcing")
    public String board(@RequestParam(required = false) List<String> platform, @RequestParam(required = false) String budget,
            @RequestParam(required = false) String status, @RequestParam(required = false) String sort,
            @RequestParam(required = false) String page, Model model) {
        model.addAttribute("board", board.board(BoardQuery.from(platform, budget, status, sort, page)));
        return "outsourcing/board";
    }

    @GetMapping("/outsourcing/{id:\\d+}")
    public String detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("detail", board.detail(id, principal == null ? null : principal.getId()));
        return "outsourcing/request";
    }

    @GetMapping("/outsourcing/new")
    public String newRequest(@RequestParam(required = false) Long sellerId, @RequestParam(required = false) Long estimateId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        model.addAttribute("form", forms.form(principal.getId(), sellerId, estimateId, AiSessionEstimates.ids(http.getSession(false))));
        return "outsourcing/request-form";
    }
}
