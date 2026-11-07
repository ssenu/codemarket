package kr.ac.mjc.codemarket.outsourcing.model;

import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;

/** 견적에 JSON으로 저장되는 마일스톤 한 줄. */
public record QuoteMilestone(String title, String description, long amount, LocalDate dueDate) {

    private static final int MAX_COUNT = 10;

    public static void validate(List<QuoteMilestone> items, long total) {
        if (items == null || items.isEmpty() || items.size() > MAX_COUNT) {
            throw BusinessException.badRequest("마일스톤은 1~10개여야 합니다.");
        }
        long sum = 0;
        for (QuoteMilestone item : items) {
            if (item == null) {
                throw BusinessException.badRequest("마일스톤 정보가 올바르지 않습니다.");
            }
            if (item.title() == null || item.title().isBlank()) {
                throw BusinessException.badRequest("마일스톤 제목을 입력해 주세요.");
            }
            if (item.amount() <= 0) {
                throw BusinessException.badRequest("마일스톤 금액은 0원보다 커야 합니다.");
            }
            // 더하기 전에 비교해 long 범위를 넘지 않게 한다.
            if (item.amount() > total - sum) {
                throw BusinessException.badRequest("마일스톤 금액의 합이 총액과 다릅니다.");
            }
            sum += item.amount();
        }
        if (sum != total) {
            throw BusinessException.badRequest("마일스톤 금액의 합이 총액과 다릅니다.");
        }
    }
}
