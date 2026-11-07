package kr.ac.mjc.codemarket.order.repository;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);

    /** 다운로드로 구매를 확정할 때 환불과 겹치지 않도록 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findWithLockByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    @Query("select o.id from Order o where o.status = :status and o.paidAt <= :cutoff order by o.id")
    List<Long> findIdsByStatusPaidBefore(@Param("status") OrderStatus status, @Param("cutoff") LocalDateTime cutoff);
}
