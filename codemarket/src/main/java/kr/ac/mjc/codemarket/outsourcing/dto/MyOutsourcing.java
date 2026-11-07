package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 내 정보(U01)의 내 외주 탭. 계약(의뢰한 것과 맡은 것), 내가 올린 요청, 내가 보낸 제안을 각각 새것부터 50개까지 보인다.
 * 금액은 원이다.
 */
public record MyOutsourcing(List<ContractCard> contracts, List<RequestCard> requests, List<ProposalCard> proposals) {

    /** 탭 옆의 수. */
    public int count() {
        return contracts.size() + requests.size() + proposals.size();
    }

    /**
     * role은 "의뢰"(내가 의뢰인) 또는 "제작"(내가 제작자)이다. note는 지금 할 일이나 기다리는 일("결제 필요", "승인 대기 · D-3")이고
     * noteBadge는 그 배지 색이다. 할 일이 내 차례면 badge-warning이다. 끝난(완료·취소) 계약은 둘 다 null이다.
     */
    public record ContractCard(long id, String title, String role, String counterpart, String statusLabel, String statusBadge,
            long total, int approvedCount, int milestoneCount, int percent, String note, String noteBadge, long roomId) {
    }

    /** kind는 "공개 요청" 또는 "지정 요청"이다. budget은 "₩3,000,000 ~ ₩5,000,000"이나 "협의"다. */
    public record RequestCard(long id, String title, String kind, String statusLabel, String statusBadge, String createdDate,
            String budget, String dueDate, String platform, long proposalCount, boolean publicRequest) {
    }

    public record ProposalCard(long requestId, String requestTitle, long price, String statusLabel, String statusBadge, String date) {
    }
}
