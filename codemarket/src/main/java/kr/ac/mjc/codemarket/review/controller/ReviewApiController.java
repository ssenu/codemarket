package kr.ac.mjc.codemarket.review.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.review.dto.ReplyRequest;
import kr.ac.mjc.codemarket.review.dto.ReviewList;
import kr.ac.mjc.codemarket.review.dto.ReviewRequest;
import kr.ac.mjc.codemarket.review.dto.ReviewView;
import kr.ac.mjc.codemarket.review.service.ReviewQueryService;
import kr.ac.mjc.codemarket.review.service.ReviewService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 리뷰 API(스펙 8.2). 조회는 공개, 작성은 구매자, 수정·삭제는 작성자, 답글은 판매자. 쓰기는 SecurityConfig가 로그인을 먼저 요구한다. */
@RestController
public class ReviewApiController {

    private final ReviewQueryService queries;
    private final ReviewService reviews;

    public ReviewApiController(ReviewQueryService queries, ReviewService reviews) {
        this.queries = queries;
        this.reviews = reviews;
    }

    @GetMapping("/api/products/{id}/reviews")
    public ApiResponse<ReviewList> productReviews(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(queries.forProduct(id, principal));
    }

    /** {@code id}는 판매자의 회원 id(users.id)다. */
    @GetMapping("/api/sellers/{id}/reviews")
    public ApiResponse<ReviewList> sellerReviews(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(queries.forSeller(id, principal));
    }

    @PostMapping("/api/products/{id}/reviews")
    public ApiResponse<ReviewView> create(@PathVariable long id, @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reviews.create(id, principal.getId(), request));
    }

    @PatchMapping("/api/reviews/{id}")
    public ApiResponse<ReviewView> update(@PathVariable long id, @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reviews.update(id, principal.getId(), request));
    }

    @DeleteMapping("/api/reviews/{id}")
    public ApiResponse<Void> delete(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        reviews.delete(id, principal.getId());
        return ApiResponse.ok();
    }

    @PostMapping("/api/reviews/{id}/reply")
    public ApiResponse<ReviewView> reply(@PathVariable long id, @Valid @RequestBody ReplyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(reviews.reply(id, principal.getId(), request));
    }
}
