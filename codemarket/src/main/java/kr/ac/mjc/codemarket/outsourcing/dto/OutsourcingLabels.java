package kr.ac.mjc.codemarket.outsourcing.dto;

import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;

/** 외주 상태를 화면에 보일 이름과 배지, 금액 표기. 채팅, 계약, 게시판, 내 정보, 알림 문구가 같은 값을 쓴다. */
public final class OutsourcingLabels {

    private OutsourcingLabels() {
    }

    public static String won(long amount) {
        return "₩%,d".formatted(amount);
    }

    /** 예산 범위. 둘 다 없으면 "협의"다. */
    public static String budget(Long min, Long max) {
        if (min != null && max != null) {
            return won(min) + " ~ " + won(max);
        }
        if (min != null) {
            return won(min) + " 이상";
        }
        return max != null ? won(max) + " 이하" : "협의";
    }

    public static String requestStatus(RequestStatus status) {
        return switch (status) {
            case OPEN -> "모집 중";
            case MATCHED -> "매칭 완료";
            case CLOSED -> "마감";
        };
    }

    public static String requestBadge(RequestStatus status) {
        return switch (status) {
            case OPEN -> "badge-success";
            case MATCHED -> "badge-primary";
            case CLOSED -> "badge-gray";
        };
    }

    public static String quoteStatus(QuoteStatus status) {
        return switch (status) {
            case SENT -> "검토 중";
            case ACCEPTED -> "수락됨";
            case DECLINED -> "거절됨";
            case SUPERSEDED -> "새 견적으로 바뀜";
        };
    }

    public static String quoteBadge(QuoteStatus status) {
        return switch (status) {
            case SENT -> "badge-primary";
            case ACCEPTED -> "badge-success";
            case DECLINED, SUPERSEDED -> "badge-gray";
        };
    }

    public static String contractStatus(ContractStatus status) {
        return switch (status) {
            case DRAFT -> "동의 대기";
            case PENDING_PAYMENT -> "결제 대기";
            case IN_PROGRESS -> "진행 중";
            case COMPLETED -> "완료";
            case CANCELLED -> "취소됨";
        };
    }

    public static String contractBadge(ContractStatus status) {
        return switch (status) {
            case DRAFT, PENDING_PAYMENT -> "badge-warning";
            case IN_PROGRESS -> "badge-primary";
            case COMPLETED -> "badge-success";
            case CANCELLED -> "badge-gray";
        };
    }

    public static String milestoneStatus(MilestoneStatus status) {
        return switch (status) {
            case PENDING -> "대기";
            case IN_PROGRESS -> "진행 중";
            case DELIVERED -> "납품됨 · 승인 대기";
            case REVISION_REQUESTED -> "수정 요청됨";
            case APPROVED -> "승인 완료";
        };
    }

    public static String milestoneBadge(MilestoneStatus status) {
        return switch (status) {
            case PENDING -> "badge-gray";
            case IN_PROGRESS -> "badge-primary";
            case DELIVERED -> "badge-warning";
            case REVISION_REQUESTED -> "badge-danger";
            case APPROVED -> "badge-success";
        };
    }
}
