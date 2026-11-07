package kr.ac.mjc.codemarket.ai.dto;

import java.util.List;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.market.model.ProductCategory;

/**
 * ai_estimate.result JSON 컬럼에 저장하는 모양(스펙 5.1: 엔티티는 String, 변환은 서비스).
 * 예: {"features":[{"name":"예약하기","description":"…","difficulty":"HIGH"}],"factors":[…],"category":"MOBILE","tags":["Flutter"]}
 * 금액과 기간은 따로 컬럼에 있다. 비중은 저장하지 않고 화면을 그릴 때 다시 계산한다.
 */
public record EstimateResult(List<Feature> features, List<Factor> factors, ProductCategory category, List<String> tags) {

    public static EstimateResult of(AiAnalysis analysis) {
        return new EstimateResult(analysis.features(), analysis.factors(), analysis.category(), analysis.tags());
    }

    /** 저장된 값도 다시 다듬어서 쓴다. */
    public AiAnalysis toAnalysis() {
        return AiAnalysis.estimated(features, factors, category, tags);
    }
}
