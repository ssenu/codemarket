package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.VersionOption;

/**
 * M03 오른쪽의 이슈 한 건. opening은 작성자의 본문이고 timeline은 댓글과 상태 변경 기록을 쓴 순서대로 담는다.
 * seller는 보는 사람이 판매자 본인인지다. 판매자 도구(상태 변경, 공개 전환)는 seller일 때만 보인다.
 * resolveOptions는 해결 버전 선택지다(승인된 버전만, 최신순).
 */
public record IssueDetail(long id, String title, String typeLabel, String typeBadge, String typeIcon, String status, String statusLabel,
        String statusBadge, boolean privateIssue, String affectedVersion, String environment, String resolvedVersion, Entry opening,
        List<Entry> timeline, boolean canComment, boolean seller, boolean canReopen, List<VersionOption> resolveOptions) {

    /**
     * 댓글이나 상태 변경 한 줄. kind는 COMMENT 또는 STATUS_CHANGE다. bodyHtml은 MarkdownRenderer의 결과라 th:utext로 그린다(댓글만).
     * text는 상태 변경 기록의 문장이고 "박지훈님이 " 뒤에 이어 붙인다. issueAuthor는 이슈를 쓴 사람인지, verifiedBuyer는 지금 구매자인지다.
     */
    public record Entry(String kind, String authorName, String initial, boolean seller, boolean admin, boolean issueAuthor,
            boolean verifiedBuyer, String date, String bodyHtml, String text) {
    }

    public boolean canAcknowledge() {
        return seller && "OPEN".equals(status);
    }

    public boolean canStart() {
        return seller && "ACKNOWLEDGED".equals(status);
    }

    public boolean canResolve() {
        return seller && "IN_PROGRESS".equals(status);
    }

    /** 해결되거나 반려되기 전이면 언제든 반려할 수 있다. */
    public boolean canReject() {
        return seller && ("OPEN".equals(status) || "ACKNOWLEDGED".equals(status) || "IN_PROGRESS".equals(status));
    }

    public boolean closed() {
        return "RESOLVED".equals(status) || "REJECTED".equals(status);
    }
}
