package kr.ac.mjc.codemarket.user.dto;

import java.math.BigDecimal;
import java.util.List;

/** 홈의 "외주 가능한 인기 제작자" 카드. ratingAvg는 리뷰가 없으면 null이다. */
public record SellerCard(long userId, String nickname, String initial, String headline, List<String> techStack,
        long productCount, long salesCount, BigDecimal ratingAvg) {

    /** 이모지처럼 두 글자로 저장되는 문자도 깨지지 않게 첫 글자를 자른다. */
    public static String initialOf(String nickname) {
        if (nickname == null || nickname.isEmpty()) {
            return "?";
        }
        return new String(Character.toChars(nickname.codePointAt(0)));
    }
}
