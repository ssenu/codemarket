package kr.ac.mjc.codemarket.user.dto;

/** 내 정보(U01)의 프로필과 설정 탭. 판매자가 아니면 sellerForm이 null이고 등록 양식을 빈칸으로 보여 준다. */
public record MyPageView(String nickname, String initial, String email, String bio, String avatarUrl, SellerForm sellerForm,
        boolean hasPassword) {

    /** techStack은 쉼표로 이은 문자열이다. 화면의 입력 칸 하나에 그대로 넣는다. */
    public record SellerForm(String sellerType, String headline, String bio, String portfolioUrl, boolean outsourcingAvailable,
            Long priceMin, Long priceMax, String techStack) {
    }
}
