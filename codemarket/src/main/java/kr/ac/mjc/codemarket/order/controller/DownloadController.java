package kr.ac.mjc.codemarket.order.controller;

import kr.ac.mjc.codemarket.common.file.FileResponses;
import kr.ac.mjc.codemarket.common.file.FileStorage;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.order.dto.DownloadFile;
import kr.ac.mjc.codemarket.order.service.DownloadService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DownloadController {

    private final DownloadService downloads;
    private final FileStorage storage;

    public DownloadController(DownloadService downloads, FileStorage storage) {
        this.downloads = downloads;
        this.storage = storage;
    }

    /** 권한 확인과 구매 확정은 트랜잭션 안에서 끝내고, 파일은 트랜잭션 밖에서 보낸다. */
    @GetMapping("/api/products/{productId}/versions/{versionId}/download")
    public ResponseEntity<Resource> download(@PathVariable long productId, @PathVariable long versionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        DownloadFile file = downloads.prepare(productId, versionId, principal.getId(), principal.isAdmin());
        return FileResponses.attachment(storage.open(file.storageKey()), file.filename());
    }
}
