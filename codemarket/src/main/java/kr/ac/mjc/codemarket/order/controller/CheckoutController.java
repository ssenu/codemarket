package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.CheckoutView;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.service.CheckoutQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class CheckoutController {

    private final CheckoutQueryService checkouts;

    public CheckoutController(CheckoutQueryService checkouts) {
        this.checkouts = checkouts;
    }

    /** 이미 결제한 주문이면 구매 내역으로 보낸다. */
    @GetMapping("/checkout/{orderId}")
    public String checkout(@PathVariable long orderId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        CheckoutView view = checkouts.checkout(orderId, principal.getId());
        if (!OrderStatus.PENDING_PAYMENT.name().equals(view.status())) {
            return "redirect:/me#purchases";
        }
        model.addAttribute("checkout", view);
        return "order/checkout";
    }
}
