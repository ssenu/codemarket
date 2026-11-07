package kr.ac.mjc.codemarket.common.error;

import kr.ac.mjc.codemarket.common.api.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** 업로드 크기 초과는 핸들러를 찾기 전에 던져지므로, 선택자가 없는 별도 advice여야 잡힌다. */
@RestControllerAdvice
public class UploadLimitExceptionHandler {

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> tooLarge(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest().body(ApiResponse.fail("파일이 너무 큽니다."));
    }
}
