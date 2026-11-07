package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MilestoneRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 마일스톤(스펙 7.5, 7.6). 제작자가 납품하면 DELIVERED, 의뢰인은 승인하거나 사유와 함께 수정을 요청한다. 수정 요청을 받은 제작자가 "수정 시작"을
 * 누르면 IN_PROGRESS로 돌아간다. 승인하면 다음 단계가 시작되고, 마지막까지 승인되면 계약이 COMPLETED가 된다. 수정 횟수는 강제하지 않는다.
 * 납품 후 7일이 지나도록 답이 없으면 매시 작업이 승인한다(auto_approved = true).
 * <p>
 * 모든 처리는 계약 행을 잠근 뒤 마일스톤을 읽고, READ COMMITTED로 실행한다. 그래서 수동 승인과 자동 승인이 겹쳐도 한 번만 승인된다.
 */
@Service
public class MilestoneService {

    private static final Logger log = LoggerFactory.getLogger(MilestoneService.class);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final MilestoneRepository milestones;
    private final ContractRepository contracts;
    private final DeliveryRepository deliveries;
    private final StoredFileRepository files;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final TransactionTemplate rowTx;
    private final Clock clock;

    public MilestoneService(MilestoneRepository milestones, ContractRepository contracts, DeliveryRepository deliveries,
            StoredFileRepository files, ChatLog chatLog, NotificationService notifications, PlatformTransactionManager txManager,
            Clock clock) {
        this.milestones = milestones;
        this.contracts = contracts;
        this.deliveries = deliveries;
        this.files = files;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.rowTx = new TransactionTemplate(txManager);
        this.rowTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deliver(long milestoneId, long sellerId, DeliverRequest request) {
        Milestone milestone = lockedMilestone(milestoneId, sellerId);
        Contract contract = milestone.getContract();
        requireSeller(contract, sellerId, "제작자만 납품할 수 있습니다.");
        if (request.link() != null && !WEB_URL.matcher(request.link()).matches()) {
            throw BusinessException.badRequest("링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있습니다.");
        }
        StoredFile file = request.fileId() == null ? null : files.findById(request.fileId())
                .filter(f -> f.getOwner().getId() == sellerId && !f.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("첨부할 수 없는 파일입니다. 다시 올려 주세요."));
        Delivery delivery = new Delivery(milestone, request.note(), request.link(), file);
        milestone.deliver(LocalDateTime.now(clock));
        deliveries.save(delivery);
        chatLog.post(Message.delivery(contract.getRoom(), contract.getSeller(), delivery), sellerId);
        notifications.notify(contract.getClient().getId(), NotificationType.DELIVERY_SUBMITTED,
                "%s님이 '%s' 단계를 납품했습니다. 7일 안에 승인하거나 수정을 요청해 주세요.".formatted(contract.getSeller().getNickname(),
                        milestone.getTitle()), ContractService.link(contract));
    }

    /**
     * 사유는 가장 최근 납품에 남긴다. 제작자가 "수정 시작"을 누를 때까지 자동 승인되지 않는다.
     * 자동 승인 기한(납품 후 7일)이 지났으면 아직 작업이 안 돌았어도 자동 승인으로 처리하고 409를 돌려준다.
     * 승인은 커밋돼야 하므로 예외는 트랜잭션 밖에서 던진다.
     */
    public void requestRevision(long milestoneId, long clientId, String reason) {
        boolean overdue = Boolean.TRUE.equals(rowTx.execute(status -> {
            Milestone milestone = lockedMilestone(milestoneId, clientId);
            Contract contract = milestone.getContract();
            requireClient(contract, clientId, "의뢰인만 수정을 요청할 수 있습니다.");
            if (autoApproveIfOverdue(contract, milestone)) {
                return true;
            }
            milestone.requestRevision();
            deliveries.findByMilestoneIdOrderByIdAsc(milestone.getId()).getLast().recordRevisionReason(reason);
            chatLog.system(contract.getRoom(), "%s님이 '%s' 단계의 수정을 요청했습니다: %s".formatted(contract.getClient().getNickname(),
                    milestone.getTitle(), reason), clientId);
            notifications.notify(contract.getSeller().getId(), NotificationType.REVISION_REQUESTED,
                    "%s님이 '%s' 단계의 수정을 요청했습니다.".formatted(contract.getClient().getNickname(), milestone.getTitle()),
                    ContractService.link(contract));
            return false;
        }));
        if (overdue) {
            throw BusinessException.conflict("자동 승인 기한이 지나 수정을 요청할 수 없습니다. 이 단계는 자동으로 승인되었습니다.");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void startRevision(long milestoneId, long sellerId) {
        Milestone milestone = lockedMilestone(milestoneId, sellerId);
        Contract contract = milestone.getContract();
        requireSeller(contract, sellerId, "제작자만 수정을 시작할 수 있습니다.");
        milestone.startRevision();
        chatLog.system(contract.getRoom(), "%s님이 '%s' 단계 수정을 시작했습니다.".formatted(contract.getSeller().getNickname(),
                milestone.getTitle()), sellerId);
    }

    /** 승인하면 그 단계의 금액이 제작자 정산으로 넘어가고 되돌릴 수 없다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void approve(long milestoneId, long clientId) {
        Milestone milestone = lockedMilestone(milestoneId, clientId);
        Contract contract = milestone.getContract();
        requireClient(contract, clientId, "의뢰인만 승인할 수 있습니다.");
        // 기한이 지난 납품은 작업보다 먼저 눌러도 자동 승인(승인 시각 = 납품 후 7일째)으로 기록한다.
        if (autoApproveIfOverdue(contract, milestone)) {
            return;
        }
        contract.approveMilestone(milestone, false, LocalDateTime.now(clock));
        recordApproval(contract, milestone, clientId);
    }

    /**
     * 납품 후 7일이 지난 DELIVERED 마일스톤을 승인하고 건수를 돌려준다(스펙 7.6). 승인 시각은 납품 후 7일째로 한다(정산 주 계산이 어긋나지 않게).
     * 한 건씩 따로 트랜잭션을 써서 한 건의 실패가 나머지를 막지 않는다.
     */
    public int autoApproveOverdue() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minus(ContractService.AUTO_APPROVE_AFTER);
        int approved = 0;
        for (Long id : milestones.findIdsByStatusDeliveredBefore(MilestoneStatus.DELIVERED, cutoff)) {
            try {
                Boolean done = rowTx.execute(status -> approveOverdue(id, cutoff));
                if (Boolean.TRUE.equals(done)) {
                    approved++;
                }
            } catch (RuntimeException e) {
                log.warn("Milestone auto-approve failed: id={}", id, e);
            }
        }
        return approved;
    }

    private boolean approveOverdue(long milestoneId, LocalDateTime cutoff) {
        Long contractId = milestones.findContractIdById(milestoneId).orElse(null);
        if (contractId == null) {
            return false;
        }
        Contract contract = contracts.findWithLockById(contractId).orElseThrow();
        Milestone milestone = find(contract, milestoneId);
        if (contract.getStatus() != ContractStatus.IN_PROGRESS || milestone.getStatus() != MilestoneStatus.DELIVERED
                || milestone.getDeliveredAt().isAfter(cutoff)) {
            return false;
        }
        contract.approveMilestone(milestone, true, milestone.getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER));
        recordApproval(contract, milestone, null);
        return true;
    }

    /** 진행 중 계약의 DELIVERED 마일스톤이 납품 후 7일을 넘겼으면 자동 승인으로 처리하고 true를 돌려준다. 계약 행을 잠근 뒤에 부른다. */
    private boolean autoApproveIfOverdue(Contract contract, Milestone milestone) {
        if (contract.getStatus() != ContractStatus.IN_PROGRESS || milestone.getStatus() != MilestoneStatus.DELIVERED) {
            return false;
        }
        LocalDateTime mark = milestone.getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER);
        if (LocalDateTime.now(clock).isBefore(mark)) {
            return false;
        }
        contract.approveMilestone(milestone, true, mark);
        recordApproval(contract, milestone, null);
        return true;
    }

    /** actorId가 null이면 자동 승인이다. 의뢰인에게도 알린다. */
    private void recordApproval(Contract contract, Milestone milestone, Long actorId) {
        boolean completed = contract.getStatus() == ContractStatus.COMPLETED;
        String done = completed ? " 모든 단계가 승인되어 계약이 완료되었습니다." : "";
        String amount = OutsourcingLabels.won(milestone.getAmount());
        String link = ContractService.link(contract);
        if (actorId == null) {
            String message = "'%s' 단계가 납품 7일이 지나 자동으로 승인되었습니다.%s".formatted(milestone.getTitle(), done);
            chatLog.system(contract.getRoom(), message, null);
            notifications.notify(contract.getSeller().getId(), NotificationType.DELIVERY_APPROVED, message, link);
            notifications.notify(contract.getClient().getId(), NotificationType.DELIVERY_APPROVED, message, link);
            return;
        }
        String client = contract.getClient().getNickname();
        chatLog.system(contract.getRoom(), "%s님이 '%s' 단계를 승인했습니다. 단계 금액(%s)은 제작자 정산으로 넘어갑니다.%s".formatted(client,
                milestone.getTitle(), amount, done), actorId);
        notifications.notify(contract.getSeller().getId(), NotificationType.DELIVERY_APPROVED,
                "%s님이 '%s' 단계를 승인했습니다.%s".formatted(client, milestone.getTitle(), done), link);
    }

    /** 계약 행을 잠근 뒤 마일스톤을 읽는다. 당사자가 아니면 마일스톤이 있는지 알리지 않는다(404). */
    private Milestone lockedMilestone(long milestoneId, long viewerId) {
        Long contractId = milestones.findContractIdById(milestoneId).orElseThrow(MilestoneService::notFound);
        Contract contract = contracts.findWithLockById(contractId).filter(c -> c.isParty(viewerId)).orElseThrow(MilestoneService::notFound);
        return find(contract, milestoneId);
    }

    private static Milestone find(Contract contract, long milestoneId) {
        return contract.getMilestones().stream().filter(m -> m.getId() == milestoneId).findFirst().orElseThrow(MilestoneService::notFound);
    }

    private static void requireSeller(Contract contract, long userId, String message) {
        if (contract.getSeller().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static void requireClient(Contract contract, long userId, String message) {
        if (contract.getClient().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static BusinessException notFound() {
        return BusinessException.notFound("마일스톤을 찾을 수 없습니다.");
    }
}
