package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 공개 요청의 제안 API(스펙 7.5). 감싼 타입과 @NotNull을 쓴다. */
public final class ProposalRequests {

    private ProposalRequests() {
    }

    public record ProposalRequest(
            @NotNull(message = "제안 금액을 입력해 주세요.") @Min(value = 1000, message = "제안 금액은 1,000원 이상이어야 합니다.")
            @Max(value = 1_000_000_000, message = "제안 금액은 10억 원까지 입력할 수 있습니다.") Long price,
            @NotBlank(message = "메시지를 입력해 주세요.") @Size(max = 2000, message = "메시지는 2,000자까지 쓸 수 있습니다.") String message) {
        public ProposalRequest {
            message = message == null ? null : message.strip();
        }
    }

    public record ProposalSent(long id) {
    }
}
