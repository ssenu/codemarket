package kr.ac.mjc.codemarket.outsourcing.model;

import java.util.List;

public enum ContractStatus {
    DRAFT, PENDING_PAYMENT, IN_PROGRESS, COMPLETED, CANCELLED;

    /** 결제가 끝난 계약. 이런 계약이 있는 방에서는 연락처를 가리지 않는다(스펙 7.5). */
    public static final List<ContractStatus> PAID = List.of(IN_PROGRESS, COMPLETED);

    /** 끝나지 않은 계약. 한 방에는 이런 계약을 하나만 둔다. */
    public static final List<ContractStatus> OPEN = List.of(DRAFT, PENDING_PAYMENT, IN_PROGRESS);
}
