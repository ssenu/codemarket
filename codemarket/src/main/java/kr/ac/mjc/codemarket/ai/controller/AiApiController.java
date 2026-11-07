package kr.ac.mjc.codemarket.ai.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.ai.dto.AiRequests.EstimateCreated;
import kr.ac.mjc.codemarket.ai.dto.AiRequests.EstimateRequest;
import kr.ac.mjc.codemarket.ai.service.AiEstimateService;
import kr.ac.mjc.codemarket.ai.service.AiEstimateService.Outcome;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /api/ai/estimates(스펙 8.2, 공개). 비회원도 부르고, CSRF 토큰은 api.js가 붙인다.
 * 저장된 견적 id는 세션에 기억해 둔다. 결과를 보는 주소는 회원이면 /ai/estimate/{id}(재열람 가능), 비회원이면
 * /ai/estimate?result={id}(이 세션에서만)이다.
 */
@RestController
public class AiApiController {

    private final AiEstimateService estimates;

    public AiApiController(AiEstimateService estimates) {
        this.estimates = estimates;
    }

    @PostMapping("/api/ai/estimates")
    public ApiResponse<EstimateCreated> create(@Valid @RequestBody EstimateRequest request,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http) {
        Long userId = principal == null ? null : principal.getId();
        Outcome outcome = estimates.estimate(request, userId, http.getRemoteAddr());
        return ApiResponse.ok(switch (outcome.kind()) {
            case SAVED -> {
                AiSessionEstimates.remember(http.getSession(), outcome.estimateId());
                String url = userId != null ? "/ai/estimate/" + outcome.estimateId() : "/ai/estimate?result=" + outcome.estimateId();
                yield new EstimateCreated("SAVED", outcome.estimateId(), url, null);
            }
            case SAMPLE -> new EstimateCreated("SAMPLE", null, "/ai/estimate?sample", null);
            case REJECTED, REFUSED -> new EstimateCreated(outcome.kind().name(), null, null, outcome.notice());
        });
    }
}
