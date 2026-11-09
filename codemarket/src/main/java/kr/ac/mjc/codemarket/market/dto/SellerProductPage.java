package kr.ac.mjc.codemarket.market.dto;

import java.util.List;

/** 내 상품 목록(P04). status는 선택한 상태 필터이고, 비어 있으면 전체다. */
public record SellerProductPage(String status, List<StatusTab> tabs, List<Row> rows) {

    public record StatusTab(String value, String label, long count, boolean active) {
    }

    /** 상품 한 줄. 버튼 표시 여부를 서버에서 정한다. */
    public record Row(long id, String title, String typeLabel, boolean executable, long minPrice, int salesCount, String status,
            String statusLabel, String rejectReason, boolean editable, boolean submittable, boolean hideable, boolean publishable) {

        public String minPriceLabel() {
            return ProductOptions.priceLabel(minPrice);
        }
    }
}
