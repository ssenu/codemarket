package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 채팅 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class ChatRequests {

    private ChatRequests() {
    }

    /** 상품 상세와 제작자 프로필의 "문의하기". productId는 상품 상세에서 눌렀을 때만 있다. */
    public record InquiryRequest(@NotNull(message = "문의할 판매자를 골라 주세요.") Long sellerId, Long productId) {
    }

    public record RoomOpened(long roomId, String url) {
    }

    /** 글(body)과 파일(fileId) 중 하나만 보낸다. 파일은 먼저 POST /api/files(purpose=CHAT)로 올린 내 파일이어야 한다. */
    public record SendRequest(@Size(max = 2000, message = "메시지는 2,000자까지 보낼 수 있습니다.") String body, Long fileId) {
    }

    /** 화면에 그린 마지막 메시지 id. 그 메시지까지 읽은 것으로 남긴다. */
    public record ReadRequest(@NotNull(message = "읽은 메시지를 알려 주세요.") Long lastMessageId) {
    }
}
