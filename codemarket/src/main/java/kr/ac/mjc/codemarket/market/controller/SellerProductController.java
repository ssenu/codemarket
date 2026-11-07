package kr.ac.mjc.codemarket.market.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.service.SellerProductQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** 내 상품 목록(P04)과 상품 등록·수정(P02). /seller/**는 SecurityConfig가 판매자만 들여보낸다. */
@Controller
public class SellerProductController {

    private final SellerProductQueryService queries;

    public SellerProductController(SellerProductQueryService queries) {
        this.queries = queries;
    }

    @GetMapping("/seller/products")
    public String list(@RequestParam(required = false) String status, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", queries.list(principal.getId(), status));
        return "market/seller-products";
    }

    @GetMapping("/seller/products/new")
    public String create(Model model) {
        model.addAttribute("form", queries.newForm());
        return "market/product-form";
    }

    @GetMapping("/seller/products/{id}/edit")
    public String edit(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("form", queries.editForm(id, principal.getId()));
        return "market/product-form";
    }
}
