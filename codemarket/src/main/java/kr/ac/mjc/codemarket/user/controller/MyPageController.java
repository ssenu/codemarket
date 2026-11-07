package kr.ac.mjc.codemarket.user.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.service.IssueQueryService;
import kr.ac.mjc.codemarket.order.service.MyPurchaseService;
import kr.ac.mjc.codemarket.outsourcing.service.MyOutsourcingService;
import kr.ac.mjc.codemarket.user.service.MyPageQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 내 정보(U01). 탭마다 주소(#purchases, #outsourcing, #issues, #settings)가 있어 알림에서 바로 연다. */
@Controller
public class MyPageController {

    private final MyPageQueryService myPage;
    private final MyPurchaseService purchases;
    private final IssueQueryService issues;
    private final MyOutsourcingService outsourcing;

    public MyPageController(MyPageQueryService myPage, MyPurchaseService purchases, IssueQueryService issues,
            MyOutsourcingService outsourcing) {
        this.myPage = myPage;
        this.purchases = purchases;
        this.issues = issues;
        this.outsourcing = outsourcing;
    }

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("me", myPage.profile(principal.getId()));
        model.addAttribute("purchases", purchases.purchases(principal.getId()));
        model.addAttribute("myIssues", issues.mine(principal.getId()));
        model.addAttribute("outsourcing", outsourcing.mine(principal.getId()));
        return "user/mypage";
    }
}
