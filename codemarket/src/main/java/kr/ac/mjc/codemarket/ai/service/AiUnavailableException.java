package kr.ac.mjc.codemarket.ai.service;

/**
 * AI를 쓸 수 없다. 사용자에게는 고정 예시를 보여 준다.
 * <ul>
 *   <li>notConfigured: API 키가 없어 아무것도 보내지 않았다.</li>
 *   <li>callFailed: 요청을 보냈거나 보내려다 실패했다(네트워크 오류, 시간 초과, API 오류, 끝까지 오지 않았거나 읽을 수 없는 응답).
 *       요금이 나갔을 수 있으므로 하루 호출 제한(AiCallGuard)에 센다.</li>
 * </ul>
 */
public class AiUnavailableException extends RuntimeException {

    private final boolean callAttempted;

    private AiUnavailableException(String message, Throwable cause, boolean callAttempted) {
        super(message, cause);
        this.callAttempted = callAttempted;
    }

    public static AiUnavailableException notConfigured() {
        return new AiUnavailableException("AI API 키가 설정되지 않았습니다.", null, false);
    }

    public static AiUnavailableException callFailed(String message, Throwable cause) {
        return new AiUnavailableException(message, cause, true);
    }

    public boolean callAttempted() {
        return callAttempted;
    }
}
