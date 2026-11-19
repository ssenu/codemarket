package kr.ac.mjc.codemarket.review.repository;

import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.Product;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 핵심 테이블(product)을 읽기만 하는 Repository. save와 delete가 열리지 않도록 JpaRepository를 상속하지 않는다.
 * 상품의 평점은 ProductService.updateRating으로만 바꾼다.
 */
public interface ReviewTargetRepository extends Repository<Product, Long> {

    @Query("select p from Product p join fetch p.seller where p.id = :id")
    Optional<Product> findProduct(@Param("id") long id);

    /** dev 샘플 리뷰(DevReviewLoader)가 샘플 상품을 이름으로 찾을 때만 쓴다. */
    @Query("select p from Product p join fetch p.seller where p.title = :title")
    List<Product> findByTitle(@Param("title") String title);
}
