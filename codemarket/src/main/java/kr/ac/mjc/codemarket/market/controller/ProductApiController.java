package kr.ac.mjc.codemarket.market.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.ProductRequest;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionCreated;
import kr.ac.mjc.codemarket.market.dto.ProductRequests.VersionRequest;
import kr.ac.mjc.codemarket.market.service.SellerProductService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 판매자 본인의 상품 API. 판매자 여부와 소유자 확인은 SellerProductService가 한다. */
@RestController
@RequestMapping("/api/products")
public class ProductApiController {

    private final SellerProductService sellerProducts;

    public ProductApiController(SellerProductService sellerProducts) {
        this.sellerProducts = sellerProducts;
    }

    @PostMapping
    public ApiResponse<ProductCreated> create(@Valid @RequestBody ProductRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(new ProductCreated(sellerProducts.create(principal.getId(), request)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable long id, @Valid @RequestBody ProductRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.update(id, principal.getId(), request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/versions")
    public ApiResponse<VersionCreated> addVersion(@PathVariable long id, @Valid @RequestBody VersionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(sellerProducts.addVersion(id, principal.getId(), request));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<Void> submit(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.submit(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/hide")
    public ApiResponse<Void> hide(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.hide(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/publish")
    public ApiResponse<Void> publish(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        sellerProducts.publish(id, principal.getId());
        return ApiResponse.ok();
    }
}
