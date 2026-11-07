package kr.ac.mjc.codemarket.notification.model;

public enum NotificationType {
    ORDER_RECEIVED,
    /** 판매자에게: 나를 지정한 외주 요청이 왔다. 채팅방으로 연결한다. */
    REQUEST_RECEIVED,
    PROPOSAL_RECEIVED,
    PROPOSAL_SELECTED,
    QUOTE_RECEIVED,
    /** 제작자에게: 의뢰인이 견적을 수락해 계약서가 만들어졌다. 계약서에 동의해야 결제로 넘어간다. */
    QUOTE_ACCEPTED,
    CONTRACT_AGREED,
    CONTRACT_PAID,
    /** 상대에게: 결제 전 계약을 한쪽이 취소했다. */
    CONTRACT_CANCELLED,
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
