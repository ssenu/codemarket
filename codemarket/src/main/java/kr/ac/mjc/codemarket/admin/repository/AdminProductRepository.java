package kr.ac.mjc.codemarket.admin.repository;

import java.util.List;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 관리자 화면의 상품 조회. 핵심 테이블이라 읽기만 한다. 상태 변경은 ProductService로 한다. */
public interface AdminProductRepository extends Repository<Product, Long> {

    @Query("select count(p) from Product p where p.status = :status")
    long countByStatus(@Param("status") ProductStatus status);

    /** 심사 대기열. 오래 기다린 상품이 먼저 온다. 요청 시각은 마지막 수정 시각(updatedAt)이다. */
    @Query("""
            select p from Product p join fetch p.seller
            where p.status = kr.ac.mjc.codemarket.market.model.ProductStatus.IN_REVIEW
            order by p.updatedAt asc, p.id asc
            """)
    List<Product> findReviewQueue();
}
