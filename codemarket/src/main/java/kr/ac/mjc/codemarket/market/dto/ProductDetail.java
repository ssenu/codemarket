package kr.ac.mjc.codemarket.market.dto;

import java.math.BigDecimal;
import java.util.List;
import kr.ac.mjc.codemarket.issue.dto.IssueStats;

/**
 * 상품 상세(M02). descriptionHtml은 MarkdownRenderer의 결과라 th:utext로 그린다.
 * buyState는 구매 상자의 버튼을 정한다: OWNER(내 상품), LOGIN(로그인 필요), PURCHASED(이미 구매),
 * UNAVAILABLE(공개 상품이 아니거나 판매 중인 등급이 없음), BUY(구매 가능). openIssueCount는 이슈 탭에 보이는 열린 이슈 수다.
 */
public record ProductDetail(long id, String title, String summary, String typeLabel, boolean executable, String category,
        String categoryLabel, String status, String statusLabel, boolean published, String latestVersion, BigDecimal ratingAvg,
        int ratingCount, int salesCount, String updatedDate, List<String> screenshotUrls, String icon, String thumbClass,
        String descriptionHtml, List<String> operatingSystems, List<String> techStack, String demoUrl, String latestFileSize,
        List<Version> versions, List<Tier> tiers, Seller seller, String buyState, boolean canDownloadVersions,
        List<ProductCard> related, long openIssueCount) {

    public static String buyState(boolean owner, boolean loggedIn, boolean purchased, boolean published, boolean hasTiers) {
        if (owner) {
            return "OWNER";
        }
        if (!loggedIn) {
            return "LOGIN";
        }
        if (purchased) {
            return "PURCHASED";
        }
        return published && hasTiers ? "BUY" : "UNAVAILABLE";
    }

    /** 판매 중인 라이선스 가운데 가장 싼 가격. 하단 구매 바에 쓴다. 라이선스가 없으면 0이다. */
    public long minPrice() {
        return tiers.stream().mapToLong(Tier::price).min().orElse(0);
    }

    public String minPriceLabel() {
        return ProductOptions.priceLabel(minPrice());
    }

    /** id는 판매자와 관리자의 내려받기 링크에 쓴다. pending은 관리자 심사 전 버전이다. 판매자와 관리자에게만 보인다. */
    public record Version(long id, String version, String date, String changelog, boolean pending) {
    }

    public record Tier(long id, String label, String description, long price) {

        public boolean free() {
            return price == 0;
        }

        public String priceLabel() {
            return ProductOptions.priceLabel(price);
        }
    }

    /** active가 false면 탈퇴한 판매자라 프로필(O01) 링크를 걸지 않는다. issueStats는 이슈 응답률과 평균 해결 시간이다. */
    public record Seller(long userId, String nickname, String initial, String headline, long productCount, boolean active,
            IssueStats issueStats) {
    }
}
