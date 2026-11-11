package kr.ac.mjc.codemarket.ai.service;

import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.ai.dto.EstimatePrefill;
import kr.ac.mjc.codemarket.ai.dto.EstimateResult;
import kr.ac.mjc.codemarket.ai.dto.EstimateView;
import kr.ac.mjc.codemarket.ai.dto.EstimateView.FeatureRow;
import kr.ac.mjc.codemarket.ai.dto.EstimateView.LevelRow;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.model.DeveloperLevel;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.ai.service.EstimateCalculator.Estimate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * 저장된 견적을 읽는 곳(스펙 7.4, 8.1). 누가 읽을 수 있는지는 여기서만 정한다.
 * <ul>
 *   <li>/ai/estimate/{id}: 회원 본인의 견적만(재열람). 남의 견적, 비회원으로 만든 견적, 관리자도 404.</li>
 *   <li>/ai/estimate?result={id}와 외주 요청서의 미리 채우기: 본인의 견적이거나 현재 세션에서 만든 견적(AiSessionEstimates).</li>
 * </ul>
 * 읽을 수 없으면 있는지 없는지 드러내지 않도록 모두 404다.
 */
@Service
public class AiEstimateQueryService {

    public static final String NOT_FOUND = "견적을 찾을 수 없습니다.";

    private final AiEstimateRepository estimates;
    private final EstimateCalculator calculator;
    private final AiRecommendationService recommendations;
    private final JsonMapper jsonMapper;

    public AiEstimateQueryService(AiEstimateRepository estimates, EstimateCalculator calculator,
            AiRecommendationService recommendations, JsonMapper jsonMapper) {
        this.estimates = estimates;
        this.calculator = calculator;
        this.recommendations = recommendations;
        this.jsonMapper = jsonMapper;
    }

    /** 회원 본인의 저장된 견적. */
    @Transactional(readOnly = true)
    public EstimateView forOwner(long estimateId, long viewerId) {
        AiEstimate estimate = estimates.findById(estimateId).filter(e -> ownedBy(e, viewerId))
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        return view(estimate, viewerId);
    }

    /** 본인 것이거나 이 세션에서 만든 견적. viewerId는 비회원이면 null이다. */
    @Transactional(readOnly = true)
    public EstimateView forSession(long estimateId, Long viewerId, Collection<Long> sessionEstimateIds) {
        return view(readable(estimateId, viewerId, sessionEstimateIds), viewerId);
    }

    /** 외주 요청서(5단계)가 쓴다. 읽을 수 있는 규칙은 forSession과 같다. */
    @Transactional(readOnly = true)
    public EstimatePrefill prefill(long estimateId, Long viewerId, Collection<Long> sessionEstimateIds) {
        AiEstimate estimate = readable(estimateId, viewerId, sessionEstimateIds);
        return new EstimatePrefill(estimate.getId(), estimate.getInput(), platform(estimate.getPlatform()),
                estimate.getMinPrice(), estimate.getMaxPrice());
    }

    /** AI를 쓸 수 없을 때의 고정 예시. 금액은 지금 설정으로 계산한다. */
    @Transactional(readOnly = true)
    public EstimateView sample(Long viewerId) {
        AiAnalysis analysis = SampleEstimate.ANALYSIS;
        Estimate numbers = calculator.calculate(analysis.difficulties());
        return view(null, true, SampleEstimate.INPUT, SampleEstimate.PLATFORM, analysis, numbers, viewerId);
    }

    private AiEstimate readable(long estimateId, Long viewerId, Collection<Long> sessionEstimateIds) {
        return estimates.findById(estimateId)
                .filter(e -> (viewerId != null && ownedBy(e, viewerId))
                        // 세션 목록은 비회원으로 만든 견적을 로그인 뒤에도 이어 보게 하는 용도다. 회원이 만든 견적은 목록에 있어도 본인만 연다.
                        || (e.getUser() == null && sessionEstimateIds.contains(e.getId())))
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private static boolean ownedBy(AiEstimate estimate, long viewerId) {
        return estimate.getUser() != null && estimate.getUser().getId() == viewerId;
    }

    private EstimateView view(AiEstimate estimate, Long viewerId) {
        AiAnalysis analysis = jsonMapper.readValue(estimate.getResult(), EstimateResult.class).toAnalysis();
        // 기능이 없는 결과는 저장하지 않지만, 이 형식 이전에 넣은 개발용 행이 남아 있을 수 있다. 계산 없이 빈 목록으로 그린다.
        Estimate numbers = analysis.features().isEmpty()
                ? new Estimate(0, 0, 0, 0, 0, 0, 0, DeveloperLevel.BEGINNER, List.of(), List.of())
                : calculator.calculate(analysis.difficulties());
        return view(estimate.getId(), false, estimate.getInput(), platform(estimate.getPlatform()), analysis, numbers, viewerId);
    }

    /** 세 수준의 금액과 기능별 시간·비중은 보는 때의 설정으로 다시 계산한다(저장하는 것은 추천 수준의 범위뿐이다). 추천은 지금의 상품과 판매자로 고른다. */
    private EstimateView view(Long id, boolean sample, String input, Platform platform, AiAnalysis analysis, Estimate numbers,
            Long viewerId) {
        List<Feature> features = analysis.features();
        List<FeatureRow> rows = IntStream.range(0, features.size())
                .mapToObj(i -> new FeatureRow(features.get(i).name(), features.get(i).description(),
                        features.get(i).difficulty().getLabel(), features.get(i).difficulty().getBadge(),
                        calculator.hours(features.get(i).difficulty()), numbers.shares().get(i)))
                .toList();
        List<LevelRow> levels = numbers.levels().stream()
                .map(l -> new LevelRow(l.level().getLabel(), l.hourlyRate(), l.minPrice(), l.maxPrice(),
                        l.level() == numbers.recommended()))
                .toList();
        return new EstimateView(id, sample, input, platform, numbers.totalHours(), numbers.workDays(), levels,
                numbers.recommended(), rows, analysis.factors(), analysis.category(), analysis.tags(),
                recommendations.recommend(analysis.category(), analysis.tags(), viewerId));
    }

    private static Platform platform(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Platform.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
