package kr.ac.mjc.codemarket.admin.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.admin.dto.RejectRequest;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.market.service.ProductService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 상품 승인과 반려. 상태 변경, 버전 공개, 판매자 알림은 ProductService가 맡는다. */
@RestController
public class AdminApiController {

    private final ProductService productService;

    public AdminApiController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping("/api/admin/products/{id}/approve")
    public ApiResponse<Void> approve(@PathVariable long id) {
        productService.approve(id);
        return ApiResponse.ok();
    }

    @PostMapping("/api/admin/products/{id}/reject")
    public ApiResponse<Void> reject(@PathVariable long id, @Valid @RequestBody RejectRequest request) {
        productService.reject(id, request.reason());
        return ApiResponse.ok();
    }
}
