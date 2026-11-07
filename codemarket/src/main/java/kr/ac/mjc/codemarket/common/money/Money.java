package kr.ac.mjc.codemarket.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {

    private Money() {
    }

    /** 금액에 요율을 곱하고 원 미만을 버린다. */
    public static long floor(long amount, BigDecimal rate) {
        return BigDecimal.valueOf(amount).multiply(rate).setScale(0, RoundingMode.FLOOR).longValueExact();
    }
}
