package kr.ac.mjc.codemarket.outsourcing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 매시 정각에 납품 후 7일이 지난 마일스톤을 자동 승인한다(스펙 7.6). 구매 자동 확정(OrderConfirmScheduler)과 같은 방식이다. */
@Component
public class MilestoneAutoApproveScheduler {

    private static final Logger log = LoggerFactory.getLogger(MilestoneAutoApproveScheduler.class);

    private final MilestoneService milestones;

    public MilestoneAutoApproveScheduler(MilestoneService milestones) {
        this.milestones = milestones;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    public void approveOverdueMilestones() {
        int approved = milestones.autoApproveOverdue();
        if (approved > 0) {
            log.info("Auto-approved {} milestones delivered more than 7 days ago", approved);
        }
    }
}
