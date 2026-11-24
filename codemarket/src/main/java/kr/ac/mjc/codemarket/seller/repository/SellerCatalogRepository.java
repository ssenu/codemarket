package kr.ac.mjc.codemarket.seller.repository;

import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.user.model.SellerType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 판매자 본인의 상품과 판매자 유형을 읽기만 하는 Repository. JpaRepository를 상속하지 않는다. */
public interface SellerCatalogRepository extends Repository<Product, Long> {

    @Query("""
            select p.id as id, p.title as title, p.type as type, p.status as status, p.minPrice as minPrice,
                   p.salesCount as salesCount, p.rejectReason as rejectReason
            from Product p
            where p.seller.id = :sellerId
            order by p.updatedAt desc, p.id desc
            """)
    List<ProductState> findProducts(@Param("sellerId") long sellerId, Pageable pageable);

    /** 원천징수 여부를 정하는 판매자 유형. */
    @Query("select s.sellerType from SellerProfile s where s.user.id = :userId")
    Optional<SellerType> findSellerType(@Param("userId") long userId);

    interface ProductState {

        Long getId();

        String getTitle();

        ProductType getType();

        ProductStatus getStatus();

        Long getMinPrice();

        Integer getSalesCount();

        String getRejectReason();
    }
}
