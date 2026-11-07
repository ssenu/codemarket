package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.LicenseKeyResponse;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders/{id}")
public class PurchaseApiController {

    private final PurchaseService purchases;

    public PurchaseApiController(PurchaseService purchases) {
        this.purchases = purchases;
    }

    @PostMapping("/license/reveal")
    public ApiResponse<LicenseKeyResponse> reveal(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new LicenseKeyResponse(purchases.revealLicense(id, principal.getId())));
    }

    @PostMapping("/refund")
    public ApiResponse<Void> refund(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        purchases.refund(id, principal.getId());
        return ApiResponse.ok();
    }
}
