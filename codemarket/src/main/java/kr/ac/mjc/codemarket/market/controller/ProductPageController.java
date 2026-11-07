package kr.ac.mjc.codemarket.market.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.service.ProductDetailService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class ProductPageController {

    private final ProductDetailService details;

    public ProductPageController(ProductDetailService details) {
        this.details = details;
    }

    @GetMapping("/products/{id}")
    public String detail(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        Long viewerId = principal == null ? null : principal.getId();
        model.addAttribute("detail", details.detail(id, viewerId, principal != null && principal.isAdmin()));
        return "market/detail";
    }
}
