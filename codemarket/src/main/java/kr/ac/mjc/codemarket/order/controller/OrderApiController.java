package kr.ac.mjc.codemarket.order.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.CreateOrderRequest;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.OrderCreated;
import kr.ac.mjc.codemarket.order.dto.OrderRequests.PayRequest;
import kr.ac.mjc.codemarket.order.service.OrderService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderApiController {

    private final OrderService orders;

    public OrderApiController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    public ApiResponse<OrderCreated> create(@Valid @RequestBody CreateOrderRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new OrderCreated(orders.create(principal.getId(), request.licenseTierId())));
    }

    /** 가격이 0원인 라이선스를 결제 화면 없이 받는다. 0원이 아니면 400이다. */
    @PostMapping("/free")
    public ApiResponse<OrderCreated> claimFree(@Valid @RequestBody CreateOrderRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new OrderCreated(orders.claimFree(principal.getId(), request.licenseTierId())));
    }

    @PostMapping("/{id}/pay")
    public ApiResponse<Void> pay(@PathVariable long id, @Valid @RequestBody PayRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        orders.pay(id, principal.getId(), request.refundPolicyAgreed());
        return ApiResponse.ok();
    }
}
