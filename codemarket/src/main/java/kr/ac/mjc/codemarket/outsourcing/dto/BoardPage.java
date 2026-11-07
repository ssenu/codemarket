package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * 외주 게시판(O02). rows는 공개 요청만이다(지정 요청은 당사자끼리의 일이라 보이지 않는다). openCount는 모집 중인 공개 요청 수다.
 * 제안 내용은 보이지 않고 수만 보인다(스펙 7.5).
 */
public record BoardPage(BoardQuery query, List<Row> rows, long total, long openCount, List<Platform> platforms,
        List<BoardQuery.Budget> budgets, List<BoardQuery.SortOption> sorts, List<PageLink> pages, String previousUrl, String nextUrl) {

    /**
     * excerpt는 요구사항의 앞부분(120자)이다. due는 "2026.12.31 마감"이나 "D-2"이고 없으면 null이다. ago는 "2시간 전"처럼 보인다.
     * ai는 AI 견적이 붙은 요청인지다.
     */
    public record Row(long id, String title, String excerpt, String platform, String budget, String due, long proposals, String ago,
            String statusLabel, String statusBadge, boolean ai, boolean open) {
    }

    public record PageLink(int number, String url, boolean active) {
    }
}
