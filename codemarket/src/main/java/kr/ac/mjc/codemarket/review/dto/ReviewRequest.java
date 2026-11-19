package kr.ac.mjc.codemarket.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 리뷰 작성과 수정에 같이 쓴다. */
public record ReviewRequest(
        @NotNull(message = "별점을 골라 주세요.")
        @Min(value = 1, message = "별점은 1점부터 5점까지 고를 수 있습니다.")
        @Max(value = 5, message = "별점은 1점부터 5점까지 고를 수 있습니다.")
        Integer rating,

        @NotBlank(message = "리뷰 내용을 입력해 주세요.")
        @Size(max = 2000, message = "리뷰는 2,000자까지 쓸 수 있습니다.")
        String body) {
}
