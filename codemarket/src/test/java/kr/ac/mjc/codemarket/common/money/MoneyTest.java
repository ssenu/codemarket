package kr.ac.mjc.codemarket.common.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void floorsBelowOneWon() {
        assertThat(Money.floor(29_000, new BigDecimal("0.15"))).isEqualTo(4_350);
        assertThat(Money.floor(8_500, new BigDecimal("0.033"))).isEqualTo(280);
        assertThat(Money.floor(800_000, new BigDecimal("0.033"))).isEqualTo(26_400);
    }
}
