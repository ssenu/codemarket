package kr.ac.mjc.codemarket.ai.model;

/** AI가 매기는 기능 난이도. 공수(일)는 설정값 app.ai.days.low·medium·high에서 정한다(스펙 3.1). */
public enum Difficulty {
    LOW("하", "badge-success"),
    MEDIUM("중", "badge-warning"),
    HIGH("상", "badge-danger");

    private final String label;
    private final String badge;

    Difficulty(String label, String badge) {
        this.label = label;
        this.badge = badge;
    }

    public String getLabel() {
        return label;
    }

    public String getBadge() {
        return badge;
    }
}
