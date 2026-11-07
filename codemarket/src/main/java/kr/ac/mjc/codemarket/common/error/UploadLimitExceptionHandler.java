package kr.ac.mjc.codemarket.common.error;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

/**
 * 업로드 오류는 핸들러를 찾기 전에 던져지므로, 선택자가 없는 별도 advice여야 잡힌다.
 * ApiExceptionHandler의 포괄 처리보다 먼저 적용되도록 순서를 앞세운다.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UploadLimitExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail("파일이 너무 큽니다."));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<Void>> malformed(MultipartException e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail("파일 업로드 요청이 올바르지 않습니다."));
    }
}
