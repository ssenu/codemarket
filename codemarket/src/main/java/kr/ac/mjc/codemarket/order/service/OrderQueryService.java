package kr.ac.mjc.codemarket.order.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderQueryService {

    private static final List<OrderStatus> PURCHASED = List.of(OrderStatus.PAID, OrderStatus.CONFIRMED);

    private final OrderRepository orders;

    public OrderQueryService(OrderRepository orders) {
        this.orders = orders;
    }

    /** 결제했고 환불하지 않은 구매자인지 확인한다. 리뷰와 이슈 작성 권한에 쓴다. 팀원 1이 호출한다. */
    @Transactional(readOnly = true)
    public boolean hasPurchased(long userId, long productId) {
        return orders.existsByBuyerIdAndProductIdAndStatusIn(userId, productId, PURCHASED);
    }

    /** 주어진 회원 가운데 이 상품을 결제했고 환불하지 않은 사람. 이슈 화면의 "구매 인증" 표시를 한 번에 정한다. */
    @Transactional(readOnly = true)
    public Set<Long> purchasedAmong(long productId, Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(orders.findBuyerIdsAmong(productId, PURCHASED, userIds));
    }
}
