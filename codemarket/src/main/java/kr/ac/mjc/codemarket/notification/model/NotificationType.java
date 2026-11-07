package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    /** 판매자에게: 나를 지정한 외주 요청이 왔다. 채팅방으로 연결한다. */
    REQUEST_RECEIVED,
    PROPOSAL_RECEIVED,
    PROPOSAL_SELECTED,
    QUOTE_RECEIVED,
    CONTRACT_AGREED,
    CONTRACT_PAID,
    DELIVERY_SUBMITTED,
    DELIVERY_APPROVED,
    REVISION_REQUESTED,
    /** 판매자에게: 내 상품에 새 이슈가 올라왔다. 72시간 응답률이 이 알림부터 시작된다. */
    ISSUE_OPENED,
    ISSUE_STATUS_CHANGED,
    ISSUE_COMMENTED,
    PRODUCT_APPROVED,
    PRODUCT_REJECTED
}
