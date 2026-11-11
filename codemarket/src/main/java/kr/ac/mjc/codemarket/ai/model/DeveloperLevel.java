package kr.ac.mjc.codemarket.ai.model;

/** AI 견적이 금액을 보여 주는 개발자 수준. 시급은 설정값 app.ai.hourly-rate.beginner·intermediate·expert에서 정한다. */
public enum DeveloperLevel {
    BEGINNER("대학생·초급", "대학생·초급 개발자도 충분히 만들 수 있어요"),
    INTERMEDIATE("중급", "중급 개발자 이상을 추천해요"),
    EXPERT("전문", "전문 개발자에게 맡기시길 추천해요");

    private final String label;
    private final String recommendation;

    DeveloperLevel(String label, String recommendation) {
        this.label = label;
        this.recommendation = recommendation;
    }

    public String getLabel() {
        return label;
    }

    /** 이 수준을 추천할 때 결과 화면에 한 줄로 보이는 문구. */
    public String getRecommendation() {
        return recommendation;
    }
}
