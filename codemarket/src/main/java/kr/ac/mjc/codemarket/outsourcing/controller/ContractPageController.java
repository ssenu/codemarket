package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.ContractQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 계약(O04). 로그인한 회원만 열고(SecurityConfig), 계약은 당사자만 본다(ContractAccess, 아니면 404). */
@Controller
public class ContractPageController {

    private final ContractQueryService contracts;

    public ContractPageController(ContractQueryService contracts) {
        this.contracts = contracts;
    }

    @GetMapping("/contracts/{id:\\d+}")
    public String contract(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("contract", contracts.page(id, principal.getId()));
        return "outsourcing/contract";
    }
}
