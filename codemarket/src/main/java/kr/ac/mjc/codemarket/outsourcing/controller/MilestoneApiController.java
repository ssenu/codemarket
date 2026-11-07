package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.RevisionRequest;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 마일스톤 API(스펙 8.2). 납품과 수정 시작은 제작자, 승인과 수정 요청은 의뢰인만 한다. 계약 당사자가 아니면 404다. */
@RestController
public class MilestoneApiController {

    private final MilestoneService milestones;

    public MilestoneApiController(MilestoneService milestones) {
        this.milestones = milestones;
    }

    @PostMapping("/api/milestones/{id}/deliver")
    public ApiResponse<Void> deliver(@PathVariable long id, @Valid @RequestBody DeliverRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        milestones.deliver(id, principal.getId(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/start-revision")
    public ApiResponse<Void> startRevision(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        milestones.startRevision(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/approve")
    public ApiResponse<Void> approve(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        milestones.approve(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/milestones/{id}/request-revision")
    public ApiResponse<Void> requestRevision(@PathVariable long id, @Valid @RequestBody RevisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        milestones.requestRevision(id, principal.getId(), request.reason());
        return ApiResponse.ok();
    }
}
