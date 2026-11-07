package kr.ac.mjc.codemarket.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** API에서는 공통 형식으로, 페이지에서는 상태 코드의 오류 페이지로 바뀐다. */
public class BusinessException extends ResponseStatusException {

    private BusinessException(HttpStatus status, String message) {
        super(status, message);
    }

    public static BusinessException badRequest(String message) {
        return new BusinessException(HttpStatus.BAD_REQUEST, message);
    }

    public static BusinessException forbidden(String message) {
        return new BusinessException(HttpStatus.FORBIDDEN, message);
    }

    public static BusinessException notFound(String message) {
        return new BusinessException(HttpStatus.NOT_FOUND, message);
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    public static BusinessException tooManyRequests(String message) {
        return new BusinessException(HttpStatus.TOO_MANY_REQUESTS, message);
    }

    @Override
    public String getMessage() {
        return getReason();
    }
}
