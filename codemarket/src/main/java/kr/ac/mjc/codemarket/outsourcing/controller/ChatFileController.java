package kr.ac.mjc.codemarket.outsourcing.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.outsourcing.service.ChatFileService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 채팅·납품 파일 다운로드. 권한 확인은 트랜잭션 안에서 끝내고 파일은 트랜잭션 밖에서 보낸다. 받기만 하므로 구매 확정 같은 부수 효과는 없다. */
@RestController
public class ChatFileController {

    private final ChatFileService chatFiles;
    private final FileStorage storage;
    private final DownloadFailurePage failurePage;

    public ChatFileController(ChatFileService chatFiles, FileStorage storage, DownloadFailurePage failurePage) {
        this.chatFiles = chatFiles;
        this.storage = storage;
        this.failurePage = failurePage;
    }

    @GetMapping("/api/files/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal) {
        DownloadFile file = chatFiles.prepare(id, principal.getId());
        Resource resource = storage.open(file.storageKey());
        if (!resource.isReadable()) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        return FileResponses.attachment(resource, file.filename());
    }

    /** 채팅 카드와 계약 화면의 파일 링크가 실패하면 브라우저에는 JSON 대신 안내 화면을 보인다. */
    @ExceptionHandler(BusinessException.class)
    public Object failed(BusinessException e, HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return failurePage.respond(e, request, principal, "/chat", "채팅으로");
    }
}
