package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/** 외주 요청 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class OutsourcingRequests {

    private OutsourcingRequests() {
    }

    /**
     * targetSellerId가 있으면 그 제작자에게만 보내는 지정 요청이고 채팅방이 함께 열린다. 없으면 게시판에 올리는 공개 요청이다.
     * aiEstimateId는 AI 견적에서 넘어왔을 때만 있다. 예산과 마감일은 고르지 않아도 된다.
     */
    public record CreateRequest(
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100, message = "제목은 100자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "요구사항을 입력해 주세요.") @Size(max = 5000, message = "요구사항은 5,000자까지 쓸 수 있습니다.") String body,
            @NotNull(message = "플랫폼을 골라 주세요.") Platform platform,
            @Min(value = 1000, message = "예산은 1,000원 이상으로 입력해 주세요.")
            @Max(value = 1_000_000_000, message = "예산은 10억 원까지 입력할 수 있습니다.") Long budgetMin,
            @Min(value = 1000, message = "예산은 1,000원 이상으로 입력해 주세요.")
            @Max(value = 1_000_000_000, message = "예산은 10억 원까지 입력할 수 있습니다.") Long budgetMax,
            LocalDate dueDate,
            Long targetSellerId,
            Long aiEstimateId) {
        public CreateRequest {
            title = title == null ? null : title.strip();
        }
    }

    /** roomId는 지정 요청일 때만 있다. url은 만든 뒤 옮겨 갈 화면이다(지정 요청은 채팅방, 공개 요청은 요청 상세). */
    public record Created(long id, Long roomId, String url) {
    }
}
