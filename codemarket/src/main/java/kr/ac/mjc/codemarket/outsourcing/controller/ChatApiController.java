package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.InquiryRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 API(스펙 8.2). 대화 당사자인지는 서비스가 확인하고, 아니면 방이 있는지도 알리지 않는다(404). */
@RestController
public class ChatApiController {

    private final ChatRoomService rooms;

    public ChatApiController(ChatRoomService rooms) {
        this.rooms = rooms;
    }

    /** "문의하기": 요청 없이 판매자와의 방을 연다. 이미 있으면 그 방을 돌려준다. */
    @PostMapping("/api/chat/rooms")
    public ApiResponse<RoomOpened> openInquiry(@Valid @RequestBody InquiryRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(rooms.openInquiry(principal.getId(), request.sellerId(), request.productId()));
    }
}
