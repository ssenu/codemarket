package kr.ac.mjc.codemarket.market.model;

public enum ProductCategory {
    AUTOMATION("업무 자동화"),
    WEB_TEMPLATE("웹 템플릿"),
    GAME("게임"),
    UTILITY("유틸리티"),
    PLUGIN("플러그인"),
    MOBILE("모바일"),
    AI_DATA("AI · 데이터"),
    ETC("기타");

    private final String label;

    ProductCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
