package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.ai.controller.AiSessionEstimates;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 외주 요청 API(스펙 8.2). 로그인은 SecurityConfig가, 누가 무엇을 할 수 있는지는 서비스가 확인한다. */
@RestController
public class OutsourcingApiController {

    private final OutsourcingRequestService requests;

    public OutsourcingApiController(OutsourcingRequestService requests) {
        this.requests = requests;
    }

    @PostMapping("/api/outsourcing/requests")
    public ApiResponse<Created> create(@Valid @RequestBody CreateRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        return ApiResponse.ok(requests.create(principal.getId(), request, AiSessionEstimates.ids(http.getSession(false))));
    }
}
