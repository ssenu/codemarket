package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * 외주 요청서(O02 요청 작성, /outsourcing/new). target이 있으면 그 제작자에게 보내는 지정 요청이고, 없으면 공개 요청이다.
 * estimate가 있으면 AI 견적에서 넘어온 것이라 body, platform, 예산이 미리 채워져 있다. minDueDate는 마감일 칸의 최솟값(오늘)이다.
 */
public record RequestForm(Target target, Estimate estimate, String body, Platform platform, Long budgetMin, Long budgetMax,
        List<Platform> platforms, String minDueDate) {

    public record Target(long userId, String nickname, String initial, String headline) {
    }

    /** url은 견적 다시 보기 주소다. 본인 것이든 이 세션에서 만든 것이든 ?result로 열린다. */
    public record Estimate(long id, long minPrice, long maxPrice, String url) {
    }
}
