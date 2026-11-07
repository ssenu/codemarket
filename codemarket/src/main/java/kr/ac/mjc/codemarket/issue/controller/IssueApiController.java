package kr.ac.mjc.codemarket.issue.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 이슈 API. 로그인은 SecurityConfig가 확인하고, 누가 무엇을 할 수 있는지는 IssueService가 확인한다. */
@RestController
public class IssueApiController {

    private final IssueService issues;

    public IssueApiController(IssueService issues) {
        this.issues = issues;
    }

    @PostMapping("/api/products/{productId}/issues")
    public ApiResponse<IssueCreated> create(@PathVariable long productId, @Valid @RequestBody CreateIssueRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(issues.create(productId, principal.getId(), principal.isAdmin(), request));
    }
}
