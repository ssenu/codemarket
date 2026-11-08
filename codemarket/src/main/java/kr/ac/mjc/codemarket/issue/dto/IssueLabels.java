package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;

/** 이슈 상태와 유형을 화면에 보여 줄 이름과 표시. 목록, 상세, 내 이슈, 알림이 같은 값을 쓴다. */
public final class IssueLabels {

    /** 열린 이슈: 판매자가 아직 끝내지 않은 것. */
    public static final List<IssueStatus> OPEN_STATUSES = List.of(IssueStatus.OPEN, IssueStatus.ACKNOWLEDGED, IssueStatus.IN_PROGRESS);

    /** 닫힌 이슈: 해결했거나 반려한 것. 작성자가 한 번 다시 열 수 있다. */
    public static final List<IssueStatus> CLOSED_STATUSES = List.of(IssueStatus.RESOLVED, IssueStatus.REJECTED);

    private IssueLabels() {
    }

    public static String statusLabel(IssueStatus status) {
        return switch (status) {
            case OPEN -> "열림";
            case ACKNOWLEDGED -> "확인됨";
            case IN_PROGRESS -> "진행 중";
            case RESOLVED -> "해결됨";
            case REJECTED -> "반려";
        };
    }

    public static String statusBadge(IssueStatus status) {
        return switch (status) {
            case OPEN -> "badge-success";
            case ACKNOWLEDGED, REJECTED -> "badge-gray";
            case IN_PROGRESS -> "badge-warning";
            case RESOLVED -> "badge-ai";
        };
    }

    /** 목록 왼쪽 상태 표시에 쓰는 아이콘 이름(icons.svg의 i-이름, style.css의 .issue-state). */
    public static String stateIcon(IssueStatus status) {
        return switch (status) {
            case OPEN, ACKNOWLEDGED -> "state-open";
            case IN_PROGRESS -> "state-progress";
            case RESOLVED -> "state-done";
            case REJECTED -> "state-rejected";
        };
    }

    public static String stateClass(IssueStatus status) {
        return switch (status) {
            case OPEN, ACKNOWLEDGED -> "state-open";
            case IN_PROGRESS -> "state-progress";
            case RESOLVED -> "state-resolved";
            case REJECTED -> "state-rejected";
        };
    }

    public static String typeLabel(IssueType type) {
        return switch (type) {
            case BUG -> "버그";
            case ENHANCEMENT -> "개선 제안";
            case QUESTION -> "질문";
        };
    }

    public static String typeBadge(IssueType type) {
        return switch (type) {
            case BUG -> "badge-danger";
            case ENHANCEMENT -> "badge-primary";
            case QUESTION -> "badge-gray";
        };
    }

    /** 유형 아이콘 이름(icons.svg의 i-이름). */
    public static String typeIcon(IssueType type) {
        return switch (type) {
            case BUG -> "bug";
            case ENHANCEMENT -> "bulb";
            case QUESTION -> "help";
        };
    }
}
