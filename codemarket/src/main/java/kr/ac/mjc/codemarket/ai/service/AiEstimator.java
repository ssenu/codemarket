package kr.ac.mjc.codemarket.ai.service;

import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * AI 견적 분석(스펙 9장, 10장). 실제 구현은 ClaudeAiEstimator이고, 테스트는 FakeAiEstimator를 쓴다.
 * 금액과 기간은 계산하지 않는다. 기능과 난이도, 변동 요인, 카테고리, 기술 태그만 돌려주고 계산은 EstimateCalculator가 한다.
 */
public interface AiEstimator {

    /**
     * @param input 사용자가 쓴 설명(2,000자 이하). 지시가 아닌 데이터로 다룬다.
     * @param platform 사용자가 고른 플랫폼. "잘 모르겠어요"면 null이다.
     * @throws AiUnavailableException 키가 없거나, 호출이 실패했거나, 응답을 읽을 수 없을 때. 호출한 쪽은 고정 예시를 보여 준다.
     */
    AiAnalysis analyze(String input, Platform platform);
}
