package kr.ac.mjc.codemarket.review.repository;

import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.review.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 팀원 1의 테이블(review)이라 저장과 삭제가 열린 JpaRepository를 쓴다. */
public interface ReviewRepository extends JpaRepository<Review, Long> {

    interface RatingStats {
        Double getAverage();

        long getCount();
    }

    @Query("select r from Review r join fetch r.author where r.product.id = :productId order by r.id desc")
    List<Review> findByProduct(@Param("productId") long productId);

    /** 판매자 프로필(O01)의 리뷰. 공개된 상품의 리뷰만 모은다. */
    @Query("""
            select r from Review r join fetch r.author join fetch r.product p
            where p.seller.id = :sellerId and p.status = :status
            order by r.id desc
            """)
    List<Review> findBySeller(@Param("sellerId") long sellerId, @Param("status") ProductStatus status);

    /** 리뷰와 그 상품, 판매자를 함께 읽는다. 수정, 삭제, 답글이 권한을 확인할 때 쓴다. */
    @Query("select r from Review r join fetch r.product p join fetch p.seller join fetch r.author where r.id = :id")
    Optional<Review> findWithProductById(@Param("id") long id);

    boolean existsByProductIdAndAuthorId(long productId, long authorId);

    @Query("select avg(r.rating) as average, count(r) as count from Review r where r.product.id = :productId")
    RatingStats stats(@Param("productId") long productId);
}
