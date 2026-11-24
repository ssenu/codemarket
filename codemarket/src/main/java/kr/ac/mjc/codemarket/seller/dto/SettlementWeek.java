package kr.ac.mjc.codemarket.seller.dto;

import java.time.LocalDate;

/**
 * 한 주(월~일)의 정산 결과. 이월된 앞 주의 매출과 수수료가 있으면 gross와 fee에 더해져 있다.
 * status는 SettlementCalculator의 "이월", "지급(모의)", "예정" 중 하나다.
 */
public record SettlementWeek(LocalDate weekStart, LocalDate weekEnd, LocalDate payDate,
        long gross, long fee, long withholding, long net, String status) {
}
