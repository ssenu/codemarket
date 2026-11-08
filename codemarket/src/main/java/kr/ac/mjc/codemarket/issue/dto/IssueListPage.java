package kr.ac.mjc.codemarket.issue.dto;

import java.util.List;

/**
 * M03 왼쪽의 이슈 목록과 상품 머리. writeState는 "+ 새 이슈" 자리에 무엇을 보일지 정한다:
 * WRITE(구매자, 작성 창), LOGIN(비회원, 로그인 버튼), BUYERS_ONLY(구매하지 않은 회원, 안내), SELLER(판매자 본인, 아무것도 없음).
 * versions는 작성 창의 발생 버전 선택지다(승인된 버전만, 최신순).
 */
public record IssueListPage(Header product, IssueQuery query, List<Row> rows, String emptyMessage, List<Filter> states,
        List<Filter> types, List<PageLink> pages, String previousUrl, String nextUrl, String writeState, List<VersionOption> versions) {

    /**
     * productVisible이 false면 숨김·재심사 중인 상품을 구매자가 보는 경우라 상품 상세(M02)로 링크를 걸지 않는다.
     * sellerActive가 false면 탈퇴한 판매자라 프로필(O01) 링크를 걸지 않는다. openCount는 유형 조건과 상관없는 열린 이슈 수다.
     */
    public record Header(long id, String title, String typeLabel, boolean executable, String latestVersion, String thumbUrl,
            String thumbClass, String icon, boolean productVisible, long sellerId, String sellerNickname, boolean sellerActive,
            IssueStats sellerStats, int versionCount, int ratingCount, long openCount) {
    }

    /** 비공개 이슈는 판매자, 관리자, 쓴 사람의 목록에만 들어온다. */
    public record Row(long id, boolean privateIssue, String title, String url, boolean selected, String typeLabel,
            String typeBadge, String stateIcon, String stateClass, String statusLabel, String statusBadge, String authorName,
            boolean verifiedBuyer, String date, String resolvedVersion, String rejectReason, long commentCount) {
    }

    public record Filter(String label, String url, boolean active, String icon) {
        public Filter(String label, String url, boolean active) {
            this(label, url, active, null);
        }
    }

    public record PageLink(int number, String url, boolean active) {
    }

    public record VersionOption(long id, String label) {
    }
}
