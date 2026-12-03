package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest;
import kr.ac.mjc.codemarket.outsourcing.service.ContractService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 계약 API(스펙 8.2). 서명과 취소는 당사자, 결제는 의뢰인만 한다. 당사자가 아니면 404다. */
@RestController
public class ContractApiController {

    private final ContractService contracts;

    public ContractApiController(ContractService contracts) {
        this.contracts = contracts;
    }

    /** 서명하고 동의한다. 본문이 없으면 400이다. */
    @PostMapping("/api/contracts/{id}/agree")
    public ApiResponse<Void> agree(@PathVariable long id, @RequestBody AgreeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        contracts.agree(id, principal.getId(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/api/contracts/{id}/pay")
    public ApiResponse<Void> pay(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        contracts.pay(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/contracts/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        contracts.cancel(id, principal.getId());
        return ApiResponse.ok();
    }
}
