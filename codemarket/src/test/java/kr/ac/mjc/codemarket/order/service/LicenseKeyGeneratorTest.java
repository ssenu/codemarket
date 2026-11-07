package kr.ac.mjc.codemarket.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LicenseKeyGeneratorTest {

    private final LicenseKeyGenerator generator = new LicenseKeyGenerator();

    @Test
    void keyHasFourGroupsWithoutConfusingCharacters() {
        assertThat(generator.generate()).matches("[A-HJ-NP-Z2-9]{4}(-[A-HJ-NP-Z2-9]{4}){3}");
    }

    @Test
    void keysDoNotRepeat() {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            keys.add(generator.generate());
        }
        assertThat(keys).hasSize(1000);
    }
}
