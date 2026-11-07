package kr.ac.mjc.codemarket.issue.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.PrivacyRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 이슈 API(스펙 8.2). 로그인은 SecurityConfig가 확인하고, 누가 무엇을 할 수 있는지는 IssueService가 확인한다. */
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

    @PostMapping("/api/issues/{id}/comments")
    public ApiResponse<CommentCreated> comment(@PathVariable long id, @Valid @RequestBody CommentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(issues.comment(id, principal.getId(), principal.isAdmin(), request.body()));
    }

    @PatchMapping("/api/issues/{id}/status")
    public ApiResponse<Void> changeStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        issues.changeStatus(id, principal.getId(), principal.isAdmin(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/issues/{id}/reopen")
    public ApiResponse<Void> reopen(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        issues.reopen(id, principal.getId(), principal.isAdmin());
        return ApiResponse.ok();
    }

    @PostMapping("/api/issues/{id}/private")
    public ApiResponse<Void> changePrivacy(@PathVariable long id, @Valid @RequestBody PrivacyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        issues.changePrivacy(id, principal.getId(), principal.isAdmin(), request.privateIssue());
        return ApiResponse.ok();
    }
}
