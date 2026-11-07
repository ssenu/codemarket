package kr.ac.mjc.codemarket.common.error;

import jakarta.servlet.http.HttpServletRequest;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** 핸들러를 찾기 전에 던져지는 예외는 컨트롤러 선택자(annotations = RestController)가 맞지 않으므로 선택자 없이 /api/ 요청만 골라 처리한다. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiRoutingExceptionHandler {

    @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class, HttpMediaTypeNotAcceptableException.class})
    public ResponseEntity<ApiResponse<Void>> routing(HttpServletRequest request, Exception e) throws Exception {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (!path.startsWith("/api/") || !(e instanceof ErrorResponse er)) {
            throw e;
        }
        String message = switch (er.getStatusCode().value()) {
            case 404 -> "요청한 주소를 찾을 수 없습니다.";
            case 405 -> "지원하지 않는 요청 방식입니다.";
            default -> "요청 형식을 확인해 주세요.";
        };
        return ResponseEntity.status(er.getStatusCode()).body(ApiResponse.fail(message));
    }
}
