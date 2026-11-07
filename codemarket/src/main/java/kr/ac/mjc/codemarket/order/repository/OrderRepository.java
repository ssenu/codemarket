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

    /**
     * 같은 구매자가 같은 상품을 이미 샀는지 잠금 없이 확인한다. 결제(pay)는 READ COMMITTED로 실행하고 상품 행 UPDATE 뒤에 호출하므로
     * 먼저 커밋된 다른 결제를 본다. 잠금 읽기로 바꾸지 않는다: 주문 행을 더 잠그면 환불(주문 행 -> 상품 행)과 잠금 순서가 뒤집혀 교착이 난다.
     */
    boolean existsByBuyerIdAndProductIdAndStatusIn(Long buyerId, Long productId, Collection<OrderStatus> statuses);

    boolean existsByProduct_Seller_IdAndStatus(Long sellerId, OrderStatus status);

    /** 행 잠금으로 같은 주문의 결제·환불·확정이 동시에 진행되지 않게 한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockById(Long id);

    Optional<Order> findFirstByBuyerIdAndLicenseTierIdAndStatusOrderByIdDesc(Long buyerId, Long licenseTierId, OrderStatus status);

    /**
     * 다운로드가 구매를 확정할 주문의 id만 잠금 없이 읽는다. 보조 인덱스를 잠그며 읽으면 환불(주문 행 -> 상품 행)과 잠금 순서가 달라
     * 교착이 나므로, 각 id를 {@link #findWithLockById}로 기본 키부터 잠근다.
     */
    @Query("select o.id from Order o where o.buyer.id = :buyerId and o.product.id = :productId and o.status in :statuses order by o.id")
    List<Long> findIdsByBuyerIdAndProductIdAndStatusIn(@Param("buyerId") Long buyerId, @Param("productId") Long productId,
            @Param("statuses") Collection<OrderStatus> statuses);

    @Query("select o.id from Order o where o.status = :status and o.paidAt <= :cutoff order by o.id")
    List<Long> findIdsByStatusPaidBefore(@Param("status") OrderStatus status, @Param("cutoff") LocalDateTime cutoff);

    List<Order> findByBuyerIdAndStatusInOrderByIdDesc(Long buyerId, Collection<OrderStatus> statuses);

    /** 주어진 회원 가운데 이 상품의 주문이 statuses 상태인 사람. 이슈 화면의 "구매 인증" 표시에 쓴다. */
    @Query("select distinct o.buyer.id from Order o where o.product.id = :productId and o.status in :statuses and o.buyer.id in :buyerIds")
    List<Long> findBuyerIdsAmong(@Param("productId") Long productId, @Param("statuses") Collection<OrderStatus> statuses,
            @Param("buyerIds") Collection<Long> buyerIds);
}
