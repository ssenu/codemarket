package kr.ac.mjc.codemarket.order.dto;

/**
 * 결제 화면(M04). 가격은 부가세 포함이고 vat = amount / 11(원 미만 버림), supply = amount - vat이다.
 * notice가 있으면 결제할 수 없는 이유이고, 결제 버튼을 보이지 않는다.
 */
public record CheckoutView(long orderId, String status, long productId, String productTitle, String typeLabel, boolean executable,
        String latestVersion, String sellerNickname, String thumbUrl, String thumbClass, String icon, String tierLabel,
        String tierDescription, long amount, long supply, long vat, String notice) {
}
