package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 요청 상세(공개 요청 상세, /outsourcing/{id}). 요청 내용은 누구나 보지만(지정 요청은 당사자만), 제안 내용은 의뢰인과 그 제안을 한 판매자만 본다.
 * 그 밖의 방문자에게는 수(proposalCount)만 보인다(스펙 7.5).
 * <ul>
 *   <li>client: 보는 사람이 의뢰인이다. proposals에 모든 제안이 있다.</li>
 *   <li>ownProposal: 보는 사람이 이 요청에 제안한 판매자면 그 제안이다.</li>
 *   <li>proposeState: 제안 칸에 무엇을 보일지. FORM(제안 작성), LOGIN(로그인 필요), NOT_SELLER(판매자 등록 필요),
 *   OUTSOURCING_OFF(외주 받기 꺼짐), CLOSED(모집이 끝남), NONE(의뢰인이거나 이미 제안함, 지정 요청).</li>
 * </ul>
 * roomId는 지정 요청에서 당사자가 볼 때 그 채팅방이다. aiRange(예상 금액 범위)와 aiUrl(그 견적 다시 보기)은 AI 견적이 붙었고 보는 사람이
 * 의뢰인일 때만 있다. AI 견적은 의뢰인의 비공개 자원이라 다른 방문자와 받는 제작자는 의뢰인이 적은 예산만 본다.
 */
public record RequestDetail(long id, String title, String body, String platform, String budget, String dueDate, String statusLabel,
        String statusBadge, String createdDate, boolean publicRequest, String clientName, String targetSellerName, String aiRange,
        String aiUrl, long proposalCount, boolean client, boolean canClose, Long roomId, String proposeState, ProposalRow ownProposal,
        List<ProposalRow> proposals) {

    /** canSelect는 의뢰인이 아직 고르지 않은 제안이고 고를 수 있는 상태인지다. roomId는 고른 뒤 열린 채팅방이다. */
    public record ProposalRow(long id, long sellerId, String sellerName, String initial, boolean sellerActive, long price, String message,
            String date, boolean selected, boolean canSelect, Long roomId) {
    }
}
