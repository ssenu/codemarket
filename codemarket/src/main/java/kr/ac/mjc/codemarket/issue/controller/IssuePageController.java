package kr.ac.mjc.codemarket.issue.controller;

import java.util.List;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueQuery;
import kr.ac.mjc.codemarket.issue.service.IssueQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 상품 이슈(M03). 목록과 상세가 한 화면이다: 왼쪽 목록, 오른쪽 이슈 한 건. 열람은 공개이고(SecurityConfig의 /products/**),
 * 누가 무엇을 보는지는 IssueQueryService가 정한다. 조건 값은 문자열로 받아 IssueQuery가 걸러 낸다.
 */
@Controller
public class IssuePageController {

    private final IssueQueryService issues;

    public IssuePageController(IssueQueryService issues) {
        this.issues = issues;
    }

    @GetMapping("/products/{productId}/issues")
    public String list(@PathVariable long productId, @RequestParam(required = false) String state,
            @RequestParam(required = false) List<String> type, @RequestParam(required = false) String page,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {
        IssueListPage list = issues.list(IssueQuery.from(productId, state, type, page), viewerId(principal), admin(principal), null);
        return render(model, list, null, principal);
    }

    @GetMapping("/products/{productId}/issues/{issueId}")
    public String detail(@PathVariable long productId, @PathVariable long issueId, @RequestParam(required = false) String state,
            @RequestParam(required = false) List<String> type, @RequestParam(required = false) String page,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {
        IssueDetail issue = issues.detail(productId, issueId, viewerId(principal), admin(principal));
        IssueListPage list = issues.list(IssueQuery.from(productId, state, type, page), viewerId(principal), admin(principal), issueId);
        return render(model, list, issue, principal);
    }

    private static String render(Model model, IssueListPage list, IssueDetail issue, UserPrincipal principal) {
        model.addAttribute("page", list);
        model.addAttribute("issue", issue);
        model.addAttribute("pageTitle", (issue == null ? "" : issue.title() + " · ") + "이슈 · " + list.product().title());
        model.addAttribute("viewerInitial", principal == null ? null : SellerCard.initialOf(principal.getNickname()));
        return "issue/issues";
    }

    private static Long viewerId(UserPrincipal principal) {
        return principal == null ? null : principal.getId();
    }

    private static boolean admin(UserPrincipal principal) {
        return principal != null && principal.isAdmin();
    }
}
