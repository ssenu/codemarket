package kr.ac.mjc.codemarket.market.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    interface CategoryCount {
        ProductCategory getCategory();

        long getCount();
    }

    interface TechCount {
        String getTech();

        long getCount();
    }

    List<Product> findBySellerIdAndStatusIn(Long sellerId, Collection<ProductStatus> statuses);

    @Query("select p.category as category, count(p) as count from Product p where p.status = :status group by p.category")
    List<CategoryCount> countByCategory(@Param("status") ProductStatus status);

    @Query("select t as tech, count(p) as count from Product p join p.techStack t where p.status = :status group by t order by count(p) desc, t asc")
    List<TechCount> countByTech(@Param("status") ProductStatus status, Pageable pageable);

    /** 최근 판매가 많은 공개 상품. 이번 주 판매가 같으면 전체 판매 수로 정렬한다. */
    @Query("""
            select p from Product p
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.PUBLISHED
            order by (select count(o) from Order o where o.product = p and o.status in :paid and o.paidAt >= :since) desc,
                     p.salesCount desc, p.id desc
            """)
    List<Product> findPopularSince(@Param("paid") Collection<OrderStatus> paid, @Param("since") LocalDateTime since, Pageable pageable);
}
