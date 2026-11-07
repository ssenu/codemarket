package kr.ac.mjc.codemarket.common.file;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Duration;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class FileController {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FileResponse(long id, String originalName, String url) {
    }

    private final FileService fileService;
    private final FileStorage storage;

    public FileController(FileService fileService, FileStorage storage) {
        this.fileService = fileService;
        this.storage = storage;
    }

    @PostMapping("/api/files")
    public ApiResponse<FileResponse> upload(@RequestParam("file") MultipartFile file, @RequestParam("purpose") FilePurpose purpose,
            @AuthenticationPrincipal UserPrincipal principal) {
        StoredFile stored = fileService.store(file, purpose, principal.getId());
        String url = stored.isPublicFile() ? "/files/" + stored.getId() : null;
        return ApiResponse.ok(new FileResponse(stored.getId(), stored.getOriginalName(), url));
    }

    @GetMapping("/files/{id}")
    public ResponseEntity<Resource> publicFile(@PathVariable long id) {
        StoredFile stored = fileService.getPublic(id);
        Resource resource = storage.open(stored.getStorageKey());
        if (!resource.isReadable()) {
            throw BusinessException.notFound("파일을 찾을 수 없습니다.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(stored.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(resource);
    }
}
