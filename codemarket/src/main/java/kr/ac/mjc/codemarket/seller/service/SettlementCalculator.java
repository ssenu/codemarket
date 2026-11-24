package kr.ac.mjc.codemarket.seller.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.money.Money;
import kr.ac.mjc.codemarket.seller.dto.SettlementItem;
import kr.ac.mjc.codemarket.seller.dto.SettlementWeek;
import kr.ac.mjc.codemarket.user.model.SellerType;
import org.springframework.stereotype.Component;

/**
 * 주별 정산 계산(스펙 7.8). DB와 시계에 의존하지 않는 순수 계산이라 같은 입력이면 항상 같은 결과를 낸다.
 * <ul>
 *   <li>월요일부터 일요일까지 한 주로 묶는다.</li>
 *   <li>원천징수는 개인 판매자만 (매출 - 수수료) × 원천징수율을 원 미만 버림. 사업자는 0원.</li>
 *   <li>지급액 = 매출 - 수수료 - 원천징수. 최소 지급액 미만이면 "이월"하고 그 주의 매출과 수수료를 다음 주에 더해 다시 계산한다.</li>
 *   <li>지급일은 그 주가 끝난 뒤 첫 수요일. 오늘이거나 지났으면 "지급(모의)", 아니면 "예정".</li>
 * </ul>
 */
@Component
public class SettlementCalculator {

    public static final String CARRIED = "이월";
    public static final String PAID = "지급(모의)";
    public static final String SCHEDULED = "예정";

    /** 주 순서(오래된 주가 먼저)로 돌려준다. 거래가 없는 주는 넣지 않는다. 이월 금액은 거래가 있는 다음 주에 더한다. */
    public List<SettlementWeek> calculate(List<SettlementItem> items, SellerType type, LocalDate today, AppProperties.Fee rules) {
        Map<LocalDate, long[]> byWeek = new TreeMap<>();
        for (SettlementItem item : items) {
            long[] sums = byWeek.computeIfAbsent(weekStart(item.settledAt().toLocalDate()), key -> new long[2]);
            sums[0] += item.amount();
            sums[1] += item.fee();
        }

        List<SettlementWeek> weeks = new ArrayList<>();
        long carriedGross = 0;
        long carriedFee = 0;
        for (Map.Entry<LocalDate, long[]> entry : byWeek.entrySet()) {
            LocalDate start = entry.getKey();
            LocalDate end = start.plusDays(6);
            LocalDate payDate = end.with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY));
            long gross = entry.getValue()[0] + carriedGross;
            long fee = entry.getValue()[1] + carriedFee;
            long withholding = type == SellerType.BUSINESS ? 0 : Money.floor(gross - fee, rules.withholding());
            long net = gross - fee - withholding;

            String status;
            if (net < rules.minPayout()) {
                status = CARRIED;
                carriedGross = gross;
                carriedFee = fee;
            } else {
                status = payDate.isAfter(today) ? SCHEDULED : PAID;
                carriedGross = 0;
                carriedFee = 0;
            }
            weeks.add(new SettlementWeek(start, end, payDate, gross, fee, withholding, net, status));
        }
        return weeks;
    }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
