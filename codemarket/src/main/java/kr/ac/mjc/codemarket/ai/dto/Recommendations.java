package kr.ac.mjc.codemarket.ai.dto;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.ProductCard;
import kr.ac.mjc.codemarket.user.dto.SellerCard;

/**
 * AI 견적 결과의 추천(스펙 7.4, 11장). reason은 추천 근거로 "카테고리 일치: 모바일", "태그 일치: Flutter, MySQL"처럼
 * 카테고리와 태그 일치만 보인다(시안의 유사도 %는 임베딩이 없어 쓰지 않는다).
 */
public record Recommendations(List<ProductPick> products, List<CreatorPick> creators) {

    public record ProductPick(ProductCard card, String reason) {
    }

    public record CreatorPick(SellerCard card, String reason) {
    }
}
