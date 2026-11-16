package kr.ac.mjc.codemarket.admin.dto;

import java.time.LocalDateTime;

/** 상품 심사 대기열의 한 줄. resubmission은 이미 공개된 적이 있는 상품이 수정되어 다시 들어왔다는 뜻이다. */
public record ReviewItem(long productId, String title, boolean executable, String sellerNickname, boolean resubmission,
        LocalDateTime requestedAt, String waiting) {
}
