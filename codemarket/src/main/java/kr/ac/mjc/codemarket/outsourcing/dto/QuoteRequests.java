package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** 견적 API의 요청과 응답(스펙 7.5 견적과 계약). 감싼 타입과 @NotNull을 쓴다. */
public final class QuoteRequests {

    private QuoteRequests() {
    }

    /** 마일스톤은 1~10개이고 금액의 합이 total과 같아야 한다(QuoteMilestone.validate). 수정 횟수는 계약서에 표시만 한다. */
    public record QuoteRequest(
            @NotNull(message = "총액을 입력해 주세요.") @Min(value = 1000, message = "견적 금액은 1,000원 이상이어야 합니다.")
            @Max(value = 1_000_000_000, message = "견적 금액은 10억 원까지 입력할 수 있습니다.") Long total,
            @NotNull(message = "수정 횟수를 입력해 주세요.") @Min(value = 0, message = "수정 횟수는 0~10회로 입력해 주세요.")
            @Max(value = 10, message = "수정 횟수는 0~10회로 입력해 주세요.") Integer revisionLimit,
            @NotBlank(message = "납품물을 입력해 주세요.") @Size(max = 1000, message = "납품물은 1,000자까지 쓸 수 있습니다.") String deliverables,
            @NotNull(message = "마일스톤을 입력해 주세요.") @Size(min = 1, max = 10, message = "마일스톤은 1~10개여야 합니다.")
            List<@Valid @NotNull(message = "마일스톤 정보가 올바르지 않습니다.") MilestoneItem> milestones) {
        public QuoteRequest {
            deliverables = deliverables == null ? null : deliverables.strip();
        }
    }

    /** dueDate는 고르지 않아도 된다. 고르면 오늘이나 그 뒤여야 한다. */
    public record MilestoneItem(
            @NotBlank(message = "마일스톤 제목을 입력해 주세요.") @Size(max = 100, message = "마일스톤 제목은 100자까지 쓸 수 있습니다.") String title,
            @Size(max = 1000, message = "마일스톤 설명은 1,000자까지 쓸 수 있습니다.") String description,
            @NotNull(message = "마일스톤 금액을 입력해 주세요.") @Min(value = 1, message = "마일스톤 금액은 0원보다 커야 합니다.") Long amount,
            LocalDate dueDate) {
        public MilestoneItem {
            title = title == null ? null : title.strip();
            description = description == null || description.isBlank() ? null : description.strip();
        }
    }

    public record QuoteSent(long id) {
    }

    /** 수락하면 계약서(DRAFT)가 만들어진다. url은 그 계약 화면이다. */
    public record Accepted(long contractId, String url) {
    }
}
