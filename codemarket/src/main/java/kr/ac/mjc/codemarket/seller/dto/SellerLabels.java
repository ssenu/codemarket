package kr.ac.mjc.codemarket.seller.dto;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.seller.service.SettlementCalculator;

/** 판매자 센터(P01, P03)의 금액, 날짜, 상태 표기. */
public final class SellerLabels {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM/dd");

    private SellerLabels() {
    }

    public static String won(long amount) {
        return "₩%,d".formatted(amount);
    }

    /** 공제 금액. 0원이면 빼기 부호를 붙이지 않는다. */
    public static String minus(long amount) {
        return amount == 0 ? won(0) : "−" + won(amount);
    }

    public static String date(LocalDate date) {
        return date.format(DATE);
    }

    public static String shortDate(LocalDate date) {
        return date.format(SHORT);
    }

    /** "2026-11-25(수)" */
    public static String dateWithDay(LocalDate date) {
        return date(date) + "(" + day(date) + ")";
    }

    /** "11/25 수" */
    public static String shortDateWithDay(LocalDate date) {
        return shortDate(date) + " " + day(date);
    }

    public static String period(LocalDate start, LocalDate end) {
        return shortDate(start) + " ~ " + shortDate(end);
    }

    /** 0.15 → "15%", 0.033 → "3.3%" */
    public static String percent(BigDecimal rate) {
        return rate.movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    /** "방금 전", "25분 전", "3시간 전", "어제", "4일 전" */
    public static String ago(LocalDateTime time, LocalDateTime now) {
        Duration elapsed = Duration.between(time, now);
        if (elapsed.toMinutes() < 1) {
            return "방금 전";
        }
        if (elapsed.toHours() < 1) {
            return elapsed.toMinutes() + "분 전";
        }
        if (elapsed.toHours() < 24) {
            return elapsed.toHours() + "시간 전";
        }
        return elapsed.toDays() < 2 ? "어제" : elapsed.toDays() + "일 전";
    }

    /** 구매자 이름은 첫 글자만 보인다. "김민준" → "김**" */
    public static String maskName(String name) {
        if (name == null || name.isBlank()) {
            return "-";
        }
        int first = name.offsetByCodePoints(0, 1);
        return name.substring(0, first) + "*".repeat(Math.max(1, name.codePointCount(first, name.length())));
    }

    public static String orderStatus(OrderStatus status) {
        return switch (status) {
            case PENDING_PAYMENT -> "결제 대기";
            case PAID -> "확정 대기";
            case CONFIRMED -> "구매 확정";
            case REFUNDED -> "환불";
        };
    }

    public static String orderBadge(OrderStatus status) {
        return switch (status) {
            case PENDING_PAYMENT, PAID -> "badge-warning";
            case CONFIRMED -> "badge-success";
            case REFUNDED -> "badge-gray";
        };
    }

    public static String settlementStatus(String status, long minPayout) {
        return switch (status) {
            case SettlementCalculator.CARRIED -> "이월 (" + won(minPayout) + " 미만)";
            case SettlementCalculator.PAID -> "지급 완료(모의)";
            default -> "지급 예정";
        };
    }

    public static String settlementBadge(String status) {
        return switch (status) {
            case SettlementCalculator.CARRIED -> "badge-gray";
            case SettlementCalculator.PAID -> "badge-success";
            default -> "badge-primary";
        };
    }

    private static String day(LocalDate date) {
        return date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.KOREAN);
    }
}
