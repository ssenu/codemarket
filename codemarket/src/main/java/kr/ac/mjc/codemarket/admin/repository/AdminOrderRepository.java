package kr.ac.mjc.codemarket.admin.repository;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.order.model.Order;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 관리자 요약의 주문 수. 읽기만 한다. */
public interface AdminOrderRepository extends Repository<Order, Long> {

    /** from 이후에 결제된 주문 수. 환불된 주문과 결제 전 주문은 세지 않는다. */
    @Query("""
            select count(o) from Order o
            where o.status in (kr.ac.mjc.codemarket.order.model.OrderStatus.PAID, kr.ac.mjc.codemarket.order.model.OrderStatus.CONFIRMED)
              and o.paidAt >= :from
            """)
    long countPaidSince(@Param("from") LocalDateTime from);
}
