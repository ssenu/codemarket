package kr.ac.mjc.codemarket.review.dto;

/**
 * 화면에 보내는 리뷰 한 건. 작성자 닉네임은 첫 글자만 보인다(시안의 "윤**").
 *
 * @param verified 지금도 결제를 유지하고 있는 구매자인지(환불하면 false)
 * @param mine     보는 사람이 쓴 리뷰인지. 수정·삭제 버튼을 보일지 정한다
 * @param canReply 보는 사람이 이 상품의 판매자이고 아직 답글이 없는지
 */
public record ReviewView(
        long id,
        long productId,
        String productTitle,
        String authorName,
        int rating,
        String body,
        String createdAt,
        boolean edited,
        boolean verified,
        boolean mine,
        String sellerName,
        String sellerReply,
        String sellerRepliedAt,
        boolean canReply) {
}
