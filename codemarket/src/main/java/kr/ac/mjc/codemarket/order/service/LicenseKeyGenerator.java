package kr.ac.mjc.codemarket.order.service;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

@Component
public class LicenseKeyGenerator {

    /** 헷갈리는 I, O, 0, 1은 뺀다. */
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int GROUPS = 4;
    private static final int GROUP_LENGTH = 4;

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder key = new StringBuilder();
        for (int group = 0; group < GROUPS; group++) {
            if (group > 0) {
                key.append('-');
            }
            for (int i = 0; i < GROUP_LENGTH; i++) {
                key.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
        }
        return key.toString();
    }
}
