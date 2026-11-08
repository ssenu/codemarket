package kr.ac.mjc.codemarket.order.controller;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.DownloadFailurePage;
import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.service.DownloadService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DownloadController {

    private final DownloadService downloads;
    private final FileStorage storage;
    private final DownloadFailurePage failurePage;

    public DownloadController(DownloadService downloads, FileStorage storage, DownloadFailurePage failurePage) {
        this.downloads = downloads;
        this.storage = storage;
        this.failurePage = failurePage;
    }

    /** 권한 확인과 구매 확정은 트랜잭션 안에서 끝내고, 파일은 트랜잭션 밖에서 보낸다. */
    @GetMapping("/api/products/{productId}/versions/{versionId}/download")
    public ResponseEntity<Resource> download(@PathVariable long productId, @PathVariable long versionId,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest request) {
        rejectOtherSites(request);
        DownloadFile file = downloads.prepare(productId, versionId, principal.getId(), principal.isAdmin());
        return FileResponses.attachment(storage.open(file.storageKey()), file.filename());
    }

    /** 내려받기는 링크로 여는 주소라, 실패하면 브라우저에는 이유와 구매 내역 링크가 있는 화면을 보인다. API 요청은 지금처럼 JSON이다. */
    @ExceptionHandler(BusinessException.class)
    public Object failed(BusinessException e, HttpServletRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        return failurePage.respond(e, request, principal, "/me#purchases", "구매 내역으로");
    }

    /**
     * 다운로드는 GET이라 다른 사이트의 링크로도 일어난다. 그러면 구매가 확정되어 환불 기간이 끝나므로,
     * 브라우저가 알려 주는 출처가 같은 출처도 주소 직접 입력(none)도 아니면 권한 확인 전에 거절한다.
     * 같은 출처여도 요청 방식(Sec-Fetch-Mode)이 있고 navigate(링크 클릭, 주소 이동)가 아니면 거절한다. 설명 속 이미지(no-cors)가 확정시키지 못하게 한다.
     * 헤더가 없으면 통과시킨다.
     */
    private static void rejectOtherSites(HttpServletRequest request) {
        String site = request.getHeader("Sec-Fetch-Site");
        String mode = request.getHeader("Sec-Fetch-Mode");
        if ((site != null && !site.equals("same-origin") && !site.equals("none")) || (mode != null && !mode.equals("navigate"))) {
            throw BusinessException.forbidden("이 사이트 안에서 내려받아 주세요.");
        }
    }
}
