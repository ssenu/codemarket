package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;

/**
 * 채팅 화면(O03). rooms는 왼쪽 대화 목록이고, room은 고른 방이다(/chat이면 null). 메시지는 화면 스크립트가 API로 가져온다.
 * unreadTotal은 목록 위의 "안 읽음" 수(모든 방의 안 읽은 메시지 합)다.
 */
public record ChatPage(List<RoomRow> rooms, long unreadTotal, Room room) {

    /** badge는 "미용실 예약 관리 앱 · 진행 중"이나 "문의"처럼 이 방이 무슨 이야기인지다. */
    public record RoomRow(long id, String counterpart, String initial, String preview, String time, long unread, String badge,
            String badgeClass, boolean active) {
    }

    /**
     * profileUserId는 상대가 이 방의 판매자이고 활동 중일 때만 있다(제작자 프로필 링크). counterpartActive가 false면 상대가 탈퇴해 보낼 수 없다.
     * masking은 결제가 끝난 계약이 없어 연락처를 가리는 방인지다. seller는 보는 사람이 이 방의 판매자(제작자)인지다.
     * canQuote는 보는 사람이 제작자이고, 상대가 활동 중이며, 끝나지 않은 계약이 없어 새 견적을 보낼 수 있는지다.
     */
    public record Room(long id, String counterpart, String initial, Long profileUserId, String subtitle, boolean counterpartActive,
            boolean masking, boolean seller, boolean canQuote, RequestInfo request, ContractInfo contract) {
    }

    /** 요청서 카드. budget은 "₩3,000,000 ~ ₩5,000,000"이나 "협의"다. */
    public record RequestInfo(long id, String title, String body, String platform, String budget, String dueDate, String statusLabel) {
    }

    /** 옆 칸의 계약 요약. 금액은 원이다. held는 보관 중인 금액(예치 총액 - 승인된 마일스톤 합)이다. */
    public record ContractInfo(long id, String title, String statusLabel, String statusBadge, int approvedCount, int milestoneCount,
            int percent, long total, long paidOut, long held, String url) {
    }
}
