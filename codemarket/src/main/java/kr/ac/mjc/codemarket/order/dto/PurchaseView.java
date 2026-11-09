package kr.ac.mjc.codemarket.order.dto;

import kr.ac.mjc.codemarket.market.dto.ProductOptions;

/**
 * 구매 내역 한 줄(U01). 라이선스 키는 끝 네 자리만 보여 주고(maskedKey), "키 보기"를 눌러야 전체를 받는다.
 * 환불한 주문은 maskedKey와 downloadVersionId가 null이다. productVisible이 false면 상품 링크를 걸지 않는다.
 */
public record PurchaseView(long orderId, long productId, String productTitle, boolean productVisible, String typeLabel,
        boolean executable, String keyLabel, String tierLabel, String sellerNickname, long amount, String status, String statusLabel,
        String paidDate, String confirmByDate, String maskedKey, boolean refundable, Long downloadVersionId, String downloadVersion,
        boolean newVersion, String thumbUrl, String thumbClass, String icon) {

    public boolean free() {
        return amount == 0;
    }

    public String amountLabel() {
        return ProductOptions.priceLabel(amount);
    }

    public static String mask(String licenseKey) {
        return "****-****-****-" + licenseKey.substring(licenseKey.length() - 4);
    }
}
