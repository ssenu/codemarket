package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.InquiryRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.ReadRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.SendRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.ChatService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 API(스펙 8.2). 대화 당사자인지는 서비스가 확인하고, 아니면 방이 있는지도 알리지 않는다(404). */
@RestController
public class ChatApiController {

    private final ChatRoomService rooms;
    private final ChatService chats;

    public ChatApiController(ChatRoomService rooms, ChatService chats) {
        this.rooms = rooms;
        this.chats = chats;
    }

    /** "문의하기": 요청 없이 판매자와의 방을 연다. 이미 있으면 그 방을 돌려준다. */
    @PostMapping("/api/chat/rooms")
    public ApiResponse<RoomOpened> openInquiry(@Valid @RequestBody InquiryRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(rooms.openInquiry(principal.getId(), request.sellerId(), request.productId()));
    }

    /** 3초마다 부른다(스펙 7.5). after가 0이면 최근 300개를 돌려준다. */
    @GetMapping("/api/chat/rooms/{id}/messages")
    public ApiResponse<List<MessageView>> messages(@PathVariable long id, @RequestParam(defaultValue = "0") long after,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(chats.messages(id, principal.getId(), after));
    }

    @PostMapping("/api/chat/rooms/{id}/messages")
    public ApiResponse<MessageView> send(@PathVariable long id, @Valid @RequestBody SendRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(chats.send(id, principal.getId(), request));
    }

    @PostMapping("/api/chat/rooms/{id}/read")
    public ApiResponse<Void> read(@PathVariable long id, @Valid @RequestBody ReadRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        chats.markRead(id, principal.getId(), request.lastMessageId());
        return ApiResponse.ok();
    }
}
