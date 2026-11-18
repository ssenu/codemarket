package kr.ac.mjc.codemarket.review.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 리뷰 탭 전체. 요약과 목록을 한 번에 보낸다.
 *
 * @param average      평균 별점(소수 첫째 자리). 리뷰가 없으면 0
 * @param distribution 5점부터 1점까지 차례로 리뷰 수
 * @param canWrite     보는 사람이 지금 리뷰를 쓸 수 있는지(구매했고 아직 쓰지 않음). 판매자 목록에서는 항상 false
 * @param loggedIn     로그인했는지. 비회원에게 "구매 후 작성" 안내를 보일 때 쓴다
 */
public record ReviewList(
        BigDecimal average,
        int count,
        List<Integer> distribution,
        List<ReviewView> reviews,
        boolean canWrite,
        boolean loggedIn) {
}
