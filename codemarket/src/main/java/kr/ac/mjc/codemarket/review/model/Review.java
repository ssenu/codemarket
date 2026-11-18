package kr.ac.mjc.codemarket.review.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.user.model.User;

/** 구매자가 상품에 남기는 리뷰. 한 사람이 한 상품에 하나만 쓰고(유일 키), 판매자는 답글을 하나 단다(스펙 7.11). */
@Entity
@Table(name = "review", uniqueConstraints = @UniqueConstraint(name = "uk_review_product_author", columnNames = {"product_id", "author_id"}))
public class Review extends BaseEntity {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Column(nullable = false)
    private int rating;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    @Column(columnDefinition = "TEXT")
    private String sellerReply;

    private LocalDateTime sellerRepliedAt;

    /** 작성자가 마지막으로 고친 시각. 고친 적이 없으면 null이다. */
    private LocalDateTime editedAt;

    protected Review() {
    }

    public Review(Product product, User author, int rating, String body) {
        this.product = product;
        this.author = author;
        this.rating = checkRating(rating);
        this.body = body;
    }

    public void update(int rating, String body, LocalDateTime now) {
        this.rating = checkRating(rating);
        this.body = body;
        this.editedAt = now;
    }

    /** 판매자 답글은 하나만 단다. 이미 있으면 409. */
    public void reply(String text, LocalDateTime now) {
        if (sellerReply != null) {
            throw BusinessException.conflict("이미 답글을 남겼습니다.");
        }
        this.sellerReply = text;
        this.sellerRepliedAt = now;
    }

    public boolean isWrittenBy(long userId) {
        return author.getId() == userId;
    }

    private static int checkRating(int rating) {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw BusinessException.badRequest("별점은 1점부터 5점까지 고를 수 있습니다.");
        }
        return rating;
    }

    public Product getProduct() {
        return product;
    }

    public User getAuthor() {
        return author;
    }

    public int getRating() {
        return rating;
    }

    public String getBody() {
        return body;
    }

    public String getSellerReply() {
        return sellerReply;
    }

    public LocalDateTime getSellerRepliedAt() {
        return sellerRepliedAt;
    }

    public LocalDateTime getEditedAt() {
        return editedAt;
    }
}
