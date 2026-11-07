package kr.ac.mjc.codemarket.issue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/** 이슈 API의 요청과 응답. 감싼 타입과 @NotNull을 쓴다(Jackson 3은 원시 타입 값이 빠지면 이유 없는 400을 낸다). */
public final class IssueRequests {

    private IssueRequests() {
    }

    /** affectedVersionId는 고르지 않아도 된다. 고르면 이 상품의 승인된 버전이어야 한다. 본문은 마크다운이다. */
    public record CreateIssueRequest(
            @NotNull(message = "유형을 골라 주세요.") IssueType type,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 100, message = "제목은 100자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "내용을 입력해 주세요.") @Size(max = 10000, message = "내용은 10,000자까지 쓸 수 있습니다.") String body,
            @Size(max = 100, message = "환경은 100자까지 쓸 수 있습니다.") String environment,
            Long affectedVersionId) {
        public CreateIssueRequest {
            title = title == null ? null : title.strip();
            environment = environment == null || environment.isBlank() ? null : environment.strip();
        }
    }

    public record IssueCreated(long id) {
    }
}
