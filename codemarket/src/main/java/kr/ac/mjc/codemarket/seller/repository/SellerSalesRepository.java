package kr.ac.mjc.codemarket.seller.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 판매자 본인의 주문(핵심 테이블 orders)을 읽기만 하는 Repository. save와 delete가 열리지 않도록 JpaRepository를 상속하지 않는다.
 * 모든 쿼리는 상품의 판매자 id를 조건으로 넣어 본인 주문만 읽는다.
 */
public interface SellerSalesRepository extends Repository<Order, Long> {

    /** 정산 대상: 구매 확정된 유료 주문. */
    @Query("""
            select o.confirmedAt as settledAt, p.title as productTitle, t.tier as tier, t.deviceLimit as deviceLimit,
                   o.amount as amount, o.feeRate as feeRate, o.feeAmount as feeAmount
            from Order o join o.product p join o.licenseTier t
            where p.seller.id = :sellerId and o.status = :status and o.amount > 0 and o.confirmedAt is not null
            order by o.confirmedAt, o.id
            """)
    List<SettledOrder> findSettled(@Param("sellerId") long sellerId, @Param("status") OrderStatus status);

    /** 결제 시각 기준 월별 매출 합계. */
    @Query("""
            select year(o.paidAt) as yr, month(o.paidAt) as mon, sum(o.amount) as total
            from Order o
            where o.product.seller.id = :sellerId and o.status in :statuses and o.paidAt >= :from
            group by year(o.paidAt), month(o.paidAt)
            """)
    List<MonthTotal> monthlySales(@Param("sellerId") long sellerId, @Param("statuses") Collection<OrderStatus> statuses,
            @Param("from") LocalDateTime from);

    @Query("""
            select o.id as id, p.id as productId, p.title as productTitle, t.tier as tier, t.deviceLimit as deviceLimit,
                   b.nickname as buyerName, o.amount as amount, o.status as status, o.paidAt as paidAt
            from Order o join o.product p join o.licenseTier t join o.buyer b
            where p.seller.id = :sellerId and o.status in :statuses
            order by o.paidAt desc, o.id desc
            """)
    List<RecentOrder> findRecent(@Param("sellerId") long sellerId, @Param("statuses") Collection<OrderStatus> statuses,
            Pageable pageable);

    interface SettledOrder {

        LocalDateTime getSettledAt();

        String getProductTitle();

        LicenseTierType getTier();

        Integer getDeviceLimit();

        Long getAmount();

        BigDecimal getFeeRate();

        Long getFeeAmount();
    }

    interface RecentOrder {

        Long getId();

        Long getProductId();

        String getProductTitle();

        LicenseTierType getTier();

        Integer getDeviceLimit();

        String getBuyerName();

        Long getAmount();

        OrderStatus getStatus();

        LocalDateTime getPaidAt();
    }
}
