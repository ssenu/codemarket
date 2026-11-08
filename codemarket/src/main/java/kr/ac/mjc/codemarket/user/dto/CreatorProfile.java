package kr.ac.mjc.codemarket.user.dto;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;
import kr.ac.mjc.codemarket.market.dto.ProductCard;

/**
 * 제작자 프로필(O01). bioHtml은 MarkdownRenderer의 결과라 th:utext로 그린다. portfolioUrl은 http(s) 주소일 때만 값이 있다.
 * ratingAvg는 공개 상품의 평점을 리뷰 수로 가중 평균한 값이고 리뷰가 없으면 null이다. history는 끝난 외주로,
 * 의뢰인의 프로젝트 이름은 싣지 않는다. own은 보는 사람이 이 제작자 본인인지다.
 * products는 판매량 순 20개까지이고 productCount는 공개 상품 전체 수다. history는 최근 20건까지이고 completedCount는 끝난 외주 전체 수다.
 */
public record CreatorProfile(long userId, String nickname, String initial, String avatarUrl, String headline, String sellerTypeLabel,
        boolean outsourcingAvailable, String joinedMonth, String priceRange, List<String> techStack, String bioHtml, String portfolioUrl,
        BigDecimal ratingAvg, int ratingCount, List<ProductCard> products, long productCount, long completedCount, long inProgressCount,
        List<History> history, IssueStats issueStats, boolean own) {

    /** title은 "모바일 앱 외주"처럼 분야만, meta는 "4주 · 300만원대 · 2026.09 완료"다. */
    public record History(String title, String meta) {
    }
}
