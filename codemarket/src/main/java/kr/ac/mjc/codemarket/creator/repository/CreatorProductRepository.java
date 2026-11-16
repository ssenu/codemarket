package kr.ac.mjc.codemarket.creator.repository;

import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 제작자 카드의 상품 수와 평점. 공개(PUBLISHED) 상품만 센다. review 테이블은 읽지 않는다. */
public interface CreatorProductRepository extends Repository<Product, Long> {

    /** ratingSum은 상품 평점 × 리뷰 수의 합이다. 공개 상품이 없는 판매자는 결과에 없다. */
    interface SellerRating {
        Long getUserId();

        Number getProductCount();

        Number getRatingSum();

        Number getRatingCount();
    }

    @Query("""
            select p.seller.id as userId, count(p) as productCount,
                   coalesce(sum(p.ratingAvg * p.ratingCount), 0) as ratingSum, coalesce(sum(p.ratingCount), 0) as ratingCount
            from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED and p.seller.id in :userIds
            group by p.seller.id
            """)
    List<SellerRating> findRatings(@Param("userIds") Collection<Long> userIds);
}
