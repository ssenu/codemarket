package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.Accepted;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteSent;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 견적 API(스펙 8.2). 보내기는 그 방의 제작자, 수락과 거절은 의뢰인만 한다. 대화 당사자가 아니면 404다. */
@RestController
public class QuoteApiController {

    private final QuoteService quotes;

    public QuoteApiController(QuoteService quotes) {
        this.quotes = quotes;
    }

    @PostMapping("/api/chat/rooms/{roomId}/quotes")
    public ApiResponse<QuoteSent> send(@PathVariable long roomId, @Valid @RequestBody QuoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(quotes.send(roomId, principal.getId(), request));
    }

    @PostMapping("/api/quotes/{id}/accept")
    public ApiResponse<Accepted> accept(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok(quotes.accept(id, principal.getId()));
    }

    @PostMapping("/api/quotes/{id}/decline")
    public ApiResponse<Void> decline(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        quotes.decline(id, principal.getId());
        return ApiResponse.ok();
    }
}
