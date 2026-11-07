package kr.ac.mjc.codemarket.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

public final class AiRequests {

    public static final int MAX_INPUT = 2_000;

    private AiRequests() {
    }

    /** POST /api/ai/estimates. platform은 "잘 모르겠어요"면 보내지 않는다(null). */
    public record EstimateRequest(
            @NotBlank(message = "만들고 싶은 프로그램을 설명해 주세요.")
            @Size(max = MAX_INPUT, message = "설명은 2,000자까지 쓸 수 있습니다.")
            String input,
            Platform platform) {
    }

    /**
     * 결과. outcome은 SAVED(저장했고 url로 결과를 본다), SAMPLE(AI를 쓸 수 없어 url의 고정 예시를 본다),
     * REJECTED(견적을 낼 수 있는 설명이 아님), REFUSED(AI가 거절함) 가운데 하나다. 뒤의 둘은 저장하지 않고 notice를 보인다.
     */
    public record EstimateCreated(String outcome, Long id, String url, String notice) {
    }
}
