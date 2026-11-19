package kr.ac.mjc.codemarket.review.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReplyRequest(
        @NotBlank(message = "답글 내용을 입력해 주세요.")
        @Size(max = 1000, message = "답글은 1,000자까지 쓸 수 있습니다.")
        String body) {
}
