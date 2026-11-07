package kr.ac.mjc.codemarket.order.service;

import java.util.List;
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
}
