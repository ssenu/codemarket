package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotNull;

/** 채팅 API의 요청과 응답. */
public final class ChatRequests {

    private ChatRequests() {
    }

    /** 상품 상세와 제작자 프로필의 "문의하기". productId는 상품 상세에서 눌렀을 때만 있다. */
    public record InquiryRequest(@NotNull(message = "문의할 판매자를 골라 주세요.") Long sellerId, Long productId) {
    }

    public record RoomOpened(long roomId, String url) {
    }
}
