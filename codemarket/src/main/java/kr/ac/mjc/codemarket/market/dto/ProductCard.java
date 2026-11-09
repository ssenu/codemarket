package kr.ac.mjc.codemarket.market.dto;

import java.math.BigDecimal;

/**
 * 상품 카드 한 장. 홈, 마켓, 상품 상세의 "함께 보면 좋은 상품"이 같이 쓴다.
 * thumbUrl이 없으면 thumbClass 배경에 카테고리 그림(icon)을 보여 준다. priceFrom이면 가격 뒤에 "~"를 붙인다.
 */
public record ProductCard(long id, String title, String typeLabel, boolean executable, String meta, String thumbUrl,
        String thumbClass, String icon, BigDecimal ratingAvg, int ratingCount, long minPrice, boolean priceFrom) {

    /** "₩29,000~" 또는 "무료". 가장 싼 등급이 무료면 "~"를 붙이지 않는다. */
    public String priceLabel() {
        return ProductOptions.priceLabel(minPrice) + (priceFrom && minPrice > 0 ? "~" : "");
    }
}
