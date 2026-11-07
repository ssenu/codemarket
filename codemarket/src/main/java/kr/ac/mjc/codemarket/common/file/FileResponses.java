package kr.ac.mjc.codemarket.common.file;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * 비공개 파일 응답. 권한 확인은 부르는 쪽이 끝낸 뒤에 쓴다. 상품 파일 다운로드가 쓰고,
 * 외주 단계의 채팅·납품 파일 다운로드(GET /api/files/{id}/download)도 같은 응답을 쓴다.
 */
public final class FileResponses {

    private FileResponses() {
    }

    /**
     * 브라우저가 열지 않고 내려받게 한다. 이름은 RFC 5987 방식(filename*=UTF-8'')으로 인코딩되므로
     * 한글, 따옴표, 세미콜론이 헤더를 깨지 못한다. nosniff 헤더는 Spring Security가 붙인다.
     */
    public static ResponseEntity<Resource> attachment(Resource resource, String filename) {
        ContentDisposition disposition = ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .body(resource);
    }
}
