package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalSent;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.RequestBoardService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 외주 요청 API(스펙 8.2). 로그인은 SecurityConfig가, 누가 무엇을 할 수 있는지는 서비스가 확인한다. */
@RestController
public class OutsourcingApiController {

    private final OutsourcingRequestService requests;
    private final RequestBoardService boardActions;

    public OutsourcingApiController(OutsourcingRequestService requests, RequestBoardService boardActions) {
        this.requests = requests;
        this.boardActions = boardActions;
    }

    @PostMapping("/api/outsourcing/requests")
    public ApiResponse<Created> create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return ApiResponse.ok(requests.create(principal.getId(), request, AiSessionEstimates.ids(http.getSession(false))));
    }

    @PostMapping("/api/outsourcing/requests/{id}/close")
    public ApiResponse<Void> close(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        boardActions.close(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/outsourcing/requests/{id}/proposals")
    public ApiResponse<ProposalSent> propose(@PathVariable long id, @Valid @RequestBody ProposalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(boardActions.propose(id, principal.getId(), request));
    }

    @PostMapping("/api/proposals/{id}/select")
    public ApiResponse<RoomOpened> select(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(boardActions.select(id, principal.getId()));
    }
}
