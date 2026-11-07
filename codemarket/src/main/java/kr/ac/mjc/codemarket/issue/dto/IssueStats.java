package kr.ac.mjc.codemarket.issue.dto;

import java.math.BigDecimal;

/**
 * 판매자의 이슈 대응 지표. responseRate는 72시간 응답률(%, 버림)이고 집계할 이슈가 없으면 null이다(스펙 7.3).
 * avgResolveDays는 최근 90일 안에 해결한 이슈의 등록부터 해결까지 평균 일수(소수 첫째 자리)이고, 없으면 null이다.
 * 하루가 안 되면 "0.4일" 대신 "1일 미만"으로 보인다.
 * openCount는 열린(열림·확인됨·진행 중) 이슈 수다. IssueStatsService.forSeller는 판매자의 공개된 상품에 달린 공개 이슈만 센다(O01이 공개 화면이라서).
 */
public record IssueStats(Integer responseRate, long answered, long eligible, BigDecimal avgResolveDays, long openCount) {

    public String responseRateLabel() {
        return responseRate == null ? "-" : responseRate + "%";
    }

    public String avgResolveLabel() {
        if (avgResolveDays == null) {
            return "-";
        }
        return avgResolveDays.compareTo(BigDecimal.ONE) < 0 ? "1일 미만" : avgResolveDays.toPlainString() + "일";
    }
}
