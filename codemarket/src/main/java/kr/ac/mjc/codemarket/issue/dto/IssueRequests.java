package kr.ac.mjc.codemarket.issue.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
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

    /** 댓글은 마크다운이다. 앞뒤 공백도 마크다운의 일부라 지우지 않는다. */
    public record CommentRequest(
            @NotBlank(message = "댓글을 입력해 주세요.") @Size(max = 5000, message = "댓글은 5,000자까지 쓸 수 있습니다.") String body) {
    }

    /** 해결(RESOLVED)은 resolvedVersionId, 반려(REJECTED)는 reason이 필요하다. 다시 열기는 작성자가 /reopen으로 한다. */
    public record StatusRequest(
            @NotNull(message = "바꿀 상태를 골라 주세요.") IssueStatus status,
            Long resolvedVersionId,
            @Size(max = 500, message = "반려 사유는 500자까지 쓸 수 있습니다.") String reason) {
        public StatusRequest {
            reason = reason == null ? null : reason.strip();
        }
    }

    public record PrivacyRequest(@NotNull(message = "공개 여부를 골라 주세요.") Boolean privateIssue) {
    }

    public record IssueCreated(long id) {
    }

    public record CommentCreated(long id) {
    }
}
