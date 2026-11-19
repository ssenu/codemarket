package kr.ac.mjc.codemarket.creator.dto;

import java.math.BigDecimal;
import java.util.List;

/** 제작자 목록 카드. ratingAvg는 공개 상품의 리뷰가 없으면 null이다. */
public record CreatorCard(long userId, String nickname, String initial, String headline, List<String> techStack,
        boolean outsourcingAvailable, BigDecimal ratingAvg, long ratingCount, long productCount) {
}
