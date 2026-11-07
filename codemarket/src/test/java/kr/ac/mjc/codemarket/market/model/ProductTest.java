package kr.ac.mjc.codemarket.market.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import org.junit.jupiter.api.Test;

class ProductTest {

    private Product draft() {
        return new Product(user(1), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "제목", "요약", "설명");
    }

    private Product inReview() {
        Product product = draft();
        product.submit(false, NOW);
        return product;
    }

    private Product published() {
        Product product = inReview();
        product.approve(NOW);
        return product;
    }

    @Test
    void newProductIsDraft() {
        assertThat(draft().getStatus()).isEqualTo(ProductStatus.DRAFT);
    }

    @Test
    void submitGoesToReview() {
        assertThat(inReview().getStatus()).isEqualTo(ProductStatus.IN_REVIEW);
    }

    @Test
    void autoApproveSkipsReview() {
        Product product = draft();
        product.submit(true, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThat(product.getPublishedAt()).isEqualTo(NOW);
    }

    @Test
    void onlyDraftCanBeSubmitted() {
        assertThatThrownBy(() -> published().submit(false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyInReviewCanBeApproved() {
        assertThatThrownBy(() -> draft().approve(NOW)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> published().approve(NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectNeedsReasonAndEditReturnsToDraft() {
        Product product = inReview();
        assertThatThrownBy(() -> product.reject(" ")).isInstanceOf(BusinessException.class);

        product.reject("설명이 부족합니다.");
        assertThat(product.getStatus()).isEqualTo(ProductStatus.REJECTED);
        assertThat(product.getRejectReason()).isEqualTo("설명이 부족합니다.");

        product.markEdited(false, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.DRAFT);
        assertThat(product.getRejectReason()).isNull();
    }

    @Test
    void editingPublishedProductGoesBackToReview() {
        Product product = published();
        product.markEdited(false, NOW);
        assertThat(product.getStatus()).isEqualTo(ProductStatus.IN_REVIEW);

        Product autoApproved = published();
        autoApproved.markEdited(true, NOW);
        assertThat(autoApproved.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
    }

    @Test
    void productInReviewCannotBeEdited() {
        assertThatThrownBy(() -> inReview().markEdited(false, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void hideAndPublishSwitch() {
        Product product = published();
        product.hide();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.HIDDEN);
        product.publish();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.PUBLISHED);
        assertThatThrownBy(() -> draft().hide()).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> draft().publish()).isInstanceOf(BusinessException.class);
    }

    @Test
    void withdrawalHidesPublishedAndInReviewOnly() {
        Product published = published();
        published.hideForWithdrawal();
        assertThat(published.getStatus()).isEqualTo(ProductStatus.HIDDEN);

        Product inReview = inReview();
        inReview.hideForWithdrawal();
        assertThat(inReview.getStatus()).isEqualTo(ProductStatus.HIDDEN);

        Product draft = draft();
        draft.hideForWithdrawal();
        assertThat(draft.getStatus()).isEqualTo(ProductStatus.DRAFT);
    }

    @Test
    void salesCountNeverGoesNegative() {
        Product product = published();
        product.increaseSales();
        product.decreaseSales();
        product.decreaseSales();
        assertThat(product.getSalesCount()).isZero();
    }

    @Test
    void ratingIsStored() {
        Product product = published();
        product.updateRating(new BigDecimal("4.8"), 312);
        assertThat(product.getRatingAvg()).isEqualByComparingTo("4.8");
        assertThat(product.getRatingCount()).isEqualTo(312);
    }

    @Test
    void ownerIsChecked() {
        assertThat(draft().isOwnedBy(1)).isTrue();
        assertThat(draft().isOwnedBy(2)).isFalse();
    }
}
