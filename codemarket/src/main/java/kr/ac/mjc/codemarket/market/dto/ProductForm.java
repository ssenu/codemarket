package kr.ac.mjc.codemarket.market.dto;

import java.util.List;

/**
 * 상품 등록·수정 화면(P02). id가 null이면 새 상품이다.
 * 새 상품은 유형을 고를 수 있어 두 유형의 라이선스 줄을 모두 그리고, 수정할 때는 자기 유형만 그린다.
 */
public record ProductForm(Long id, String status, String statusLabel, String rejectReason, boolean editable, String type,
        String category, String title, String summary, String description, String demoUrl, List<Screenshot> screenshots,
        List<Choice> categories, List<Choice> operatingSystems, List<String> techStack, List<TierGroup> tierGroups,
        List<VersionRow> versions, String feePercent) {

    public record Screenshot(long id, String url) {
    }

    public record Choice(String value, String label, boolean selected) {
    }

    public record TierGroup(String type, String typeLabel, boolean visible, List<TierRow> rows) {
    }

    /** deviceLimit이 null이면 무제한(라이선스 키) 또는 기기 수가 없는 등급이다. */
    public record TierRow(String tier, Integer deviceLimit, String label, String description, boolean checked, Long price) {
    }

    public record VersionRow(String version, String date, String changelog, String fileName, boolean pending) {
    }
}
