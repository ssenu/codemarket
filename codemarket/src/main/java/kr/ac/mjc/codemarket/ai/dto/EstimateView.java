package kr.ac.mjc.codemarket.ai.dto;

import java.util.List;
import kr.ac.mjc.codemarket.ai.model.DeveloperLevel;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * A01의 결과 한 건. 저장된 견적이면 id가 있고, 고정 예시(sample)면 id가 null이다. 사용자 입력과 AI가 쓴 글은 모두 th:text로만 그린다.
 * 세 수준(대학생·초급, 중급, 전문)의 금액 범위는 저장하지 않고 볼 때의 설정으로 계산한다.
 * estimateId가 붙은 외주 요청서에는 저장해 둔 추천 수준의 범위가 예산으로 미리 채워진다.
 */
public record EstimateView(Long id, boolean sample, String input, Platform platform, int totalHours, int workDays,
        List<LevelRow> levels, DeveloperLevel recommended, List<FeatureRow> features, List<Factor> factors,
        ProductCategory category, List<String> tags, Recommendations recommendations) {

    /** 한 수준의 금액 범위. recommended는 추천 수준이라 강조해 그린다. */
    public record LevelRow(String label, long hourlyRate, long minPrice, long maxPrice, boolean recommended) {
    }

    /** share는 전체 시간 중 이 기능의 비중(%)이고 hours는 이 기능의 작업 시간이다. */
    public record FeatureRow(String name, String description, String difficultyLabel, String badge, int hours, int share) {
    }

    public String recommendation() {
        return recommended.getRecommendation();
    }

    /** 하루 8시간 기준의 기간. 열흘 안쪽이면 일수, 그 이상이면 주 단위(주 5일)에 일수를 덧붙인다. */
    public String durationText() {
        if (workDays < 10) {
            return "약 " + workDays + "일";
        }
        return "약 " + (workDays + 4) / 5 + "주 (" + workDays + "일)";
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
