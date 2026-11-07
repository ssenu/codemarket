package kr.ac.mjc.codemarket.ai.dto;

import java.util.List;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * A01의 결과 한 건. 저장된 견적이면 id가 있고, 고정 예시(sample)면 id가 null이다. 사용자 입력과 AI가 쓴 글은 모두 th:text로만 그린다.
 * 외주 요청 주소(/outsourcing/new)는 5단계에서 만든다. estimateId가 붙으면 요청서에 설명과 금액 범위를 미리 채운다.
 */
public record EstimateView(Long id, boolean sample, String input, Platform platform, long minPrice, long maxPrice,
        int minWeeks, int maxWeeks, int totalDays, long dayRate, List<FeatureRow> features, List<Factor> factors,
        ProductCategory category, List<String> tags, Recommendations recommendations) {

    /** share는 전체 공수 중 이 기능의 비중(%)이다. */
    public record FeatureRow(String name, String description, String difficultyLabel, String badge, int share) {
    }

    public String weekRange() {
        return minWeeks == maxWeeks ? "약 " + minWeeks + "주" : minWeeks + " ~ " + maxWeeks + "주";
    }

    /** 공개 요청으로 올리기. 고정 예시는 사용자의 견적이 아니므로 아무것도 채우지 않는다. */
    public String outsourcingUrl() {
        return id == null ? "/outsourcing/new" : "/outsourcing/new?estimateId=" + id;
    }

    /** 추천 제작자에게 외주 요청(제작자 지정 요청). */
    public String requestUrl(long sellerId) {
        return "/outsourcing/new?sellerId=" + sellerId + (id == null ? "" : "&estimateId=" + id);
    }
}
