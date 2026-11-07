package kr.ac.mjc.codemarket.outsourcing.model;

/** 외주 요청과 AI 견적의 플랫폼. 화면에는 label을 보인다. */
public enum Platform {
    WEB("웹"),
    MOBILE("모바일 앱"),
    PC("PC 프로그램"),
    OTHER("기타");

    private final String label;

    Platform(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
