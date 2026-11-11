package kr.ac.mjc.codemarket.ai.service;

import java.util.List;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Factor;
import kr.ac.mjc.codemarket.ai.service.AiAnalysis.Feature;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/**
 * API 키가 없거나 AI 호출이 실패했을 때 보여 주는 고정 예시(스펙 7.4). 저장하지 않고 하루 횟수에도 넣지 않는다.
 * 간단한 예약 앱 수준의 26시간짜리 예시라 기본 설정에서는 초급 24만~38만 원, 중급 52만~78만 원, 전문 93만~141만 원, 약 4일이 나온다.
 * dev 샘플 데이터의 저장된 견적도 이 내용을 쓴다.
 */
public final class SampleEstimate {

    public static final String INPUT = "미용실 예약 앱이 필요해요. 손님은 앱으로 디자이너와 시간을 골라 예약하고, "
            + "사장님은 웹에서 예약 현황을 보고 싶어요. 노쇼가 많아서 예약금도 받고 싶습니다.";

    public static final Platform PLATFORM = Platform.MOBILE;

    public static final AiAnalysis ANALYSIS = AiAnalysis.estimated(
            List.of(
                    new Feature("회원 · 로그인", "손님 소셜 로그인, 사장님 계정", Difficulty.LOW),
                    new Feature("예약하기", "디자이너·시술·시간 선택, 중복 예약 방지", Difficulty.MEDIUM),
                    new Feature("예약금 결제", "PG 연동, 취소할 때의 환불 규칙", Difficulty.MEDIUM),
                    new Feature("관리자 예약 현황", "캘린더로 보기, 예약 변경과 취소", Difficulty.LOW),
                    new Feature("예약 알림", "예약 하루 전 알림 보내기", Difficulty.TRIVIAL)),
            List.of(
                    new Factor("디자인 수준", "기본 템플릿이면 낮아지고, 브랜드에 맞춘 디자인이면 15~25% 늘어납니다."),
                    new Factor("지점 수", "여러 매장을 한 앱에서 관리하면 10~20% 늘어납니다."),
                    new Factor("앱 출시 방식", "iOS와 안드로이드 스토어에 모두 내면 심사 대응 비용이 더 듭니다."),
                    new Factor("기존 시스템 연동", "쓰고 있는 POS나 예약 서비스와 연결하면 따로 산정합니다.")),
            ProductCategory.MOBILE,
            List.of("Flutter", "Next.js", "MySQL"));

    private SampleEstimate() {
    }
}
