package kr.ac.mjc.codemarket.policy.controller;

import java.util.Map;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 정책 안내(스펙 8.1). 정해진 네 페이지만 보여 주고, 다른 이름은 404다. */
@Controller
public class PolicyController {

    /** 주소의 이름과 화면 제목. 순서대로 상단 탭에 나온다. */
    private static final Map<String, String> POLICIES = Map.of(
            "terms", "이용약관",
            "privacy", "개인정보처리방침",
            "refund", "환불 정책",
            "safe-trade", "안전거래 정책");

    @GetMapping("/policies/{name}")
    public String policy(@PathVariable String name, Model model) {
        String title = POLICIES.get(name);
        if (title == null) {
            throw BusinessException.notFound("정책 페이지를 찾을 수 없습니다.");
        }
        model.addAttribute("policyName", name);
        model.addAttribute("policyTitle", title);
        return "policy/" + name;
    }
}
