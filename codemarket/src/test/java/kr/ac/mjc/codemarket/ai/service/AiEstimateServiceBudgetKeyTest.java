package kr.ac.mjc.codemarket.ai.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AiEstimateServiceBudgetKeyTest {

    @Test
    void ipv6AddressesInTheSame64BitRangeShareOneKey() {
        assertThat(AiEstimateService.budgetKey("2001:db8:1:2:aaaa:bbbb:cccc:dddd"))
                .isEqualTo(AiEstimateService.budgetKey("2001:db8:1:2::1"))
                .endsWith("/64");
        assertThat(AiEstimateService.budgetKey("1.2.3.4")).isEqualTo("1.2.3.4");
    }

    @Test
    void aNonNumericValueWithAColonIsKeptAsIsWithoutAnyNameLookup() {
        long start = System.nanoTime();
        String key = AiEstimateService.budgetKey("evil:example.com");

        assertThat(key).isEqualTo("evil:example.com").isNotEqualTo(AiEstimateService.budgetKey("2001:db8:1:2::1"));
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(500);
    }
}
