package kr.ac.mjc.codemarket.outsourcing.controller;

import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.service.ChatQueryService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/** 채팅(O03). 로그인한 회원만 열고(SecurityConfig), 방은 대화 당사자만 연다(ChatAccess, 아니면 404). 메시지는 chat.js가 API로 가져온다. */
@Controller
public class ChatPageController {

    private final ChatQueryService chats;

    public ChatPageController(ChatQueryService chats) {
        this.chats = chats;
    }

    @GetMapping("/chat")
    public String list(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", chats.page(principal.getId(), null));
        return "chat/chat";
    }

    @GetMapping("/chat/{roomId:\\d+}")
    public String room(@PathVariable long roomId, @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", chats.page(principal.getId(), roomId));
        return "chat/chat";
    }
}
