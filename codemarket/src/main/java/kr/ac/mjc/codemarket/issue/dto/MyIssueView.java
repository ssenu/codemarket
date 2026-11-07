package kr.ac.mjc.codemarket.issue.dto;

/**
 * 내 정보(U01)의 "내 이슈" 한 줄. url은 M03 상세 주소다. canOpen이 false면 환불한 뒤 상품이 내려가 더는 볼 수 없는 이슈라
 * 링크를 걸지 않는다. commentCount는 상태 변경 기록을 뺀 댓글 수다.
 */
public record MyIssueView(long id, String title, String url, boolean canOpen, String productTitle, String typeLabel, String typeBadge,
        String stateIcon, String stateClass, String statusLabel, String statusBadge, String resolvedVersion, boolean privateIssue,
        long commentCount, String date) {
}
