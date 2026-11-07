package kr.ac.mjc.codemarket.order.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매시 정각에 결제 후 7일이 지난 주문을 구매 확정한다(스펙 7.6). */
@Component
public class OrderConfirmScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderConfirmScheduler.class);

    private final PurchaseService purchases;

    public OrderConfirmScheduler(PurchaseService purchases) {
        this.purchases = purchases;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void confirmOverdueOrders() {
        int confirmed = purchases.confirmOverdue();
        if (confirmed > 0) {
            log.info("Auto-confirmed {} orders paid more than 7 days ago", confirmed);
        }
    }
}
