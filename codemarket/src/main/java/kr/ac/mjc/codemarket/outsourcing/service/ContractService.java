package kr.ac.mjc.codemarket.outsourcing.service;

import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.payment.PaymentCompensation;
import kr.ac.mjc.codemarket.common.payment.PaymentGateway;
import kr.ac.mjc.codemarket.common.payment.PaymentRequest;
import kr.ac.mjc.codemarket.common.payment.PaymentResult;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.order.model.Payment;
import kr.ac.mjc.codemarket.order.repository.PaymentRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.AgreeRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Signature;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 계약 서명, 결제, 취소(스펙 7.5, O04). 양측이 서명하면 결제 대기(PENDING_PAYMENT), 의뢰인이 결제하면 진행 중(IN_PROGRESS)이 되고 첫 마일스톤이 시작된다.
 * 결제 전에는 어느 쪽이든 취소할 수 있다.
 * <p>
 * 모든 메서드는 계약 행을 잠그는 조회로 시작하고 READ COMMITTED로 실행한다. 잠금을 기다린 뒤에는 앞선 요청(다른 쪽의 서명, 탈퇴로 인한 취소)이
 * 커밋한 값을 읽는다. 결제는 상품 결제(OrderService.pay)와 같은 규칙을 따른다: 바깥 트랜잭션에 합류하지 않고, 승인 뒤 DB가 롤백되면
 * 승인을 취소한다(PaymentCompensation). 결제 기록의 contract_id가 유일 키라 같은 계약이 두 번 결제되지 않는다.
 */
@Service
public class ContractService {

    /** 납품 후 이 기간 안에 의뢰인이 승인하거나 수정을 요청하지 않으면 자동으로 승인된다(스펙 7.6). */
    public static final Duration AUTO_APPROVE_AFTER = Duration.ofDays(7);

    private final ContractAccess access;
    private final PaymentRepository payments;
    private final OutsourcingRequestRepository requests;
    private final PaymentGateway gateway;
    private final PaymentCompensation compensation;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final AppProperties properties;
    private final Clock clock;

    public ContractService(ContractAccess access, PaymentRepository payments, OutsourcingRequestRepository requests, PaymentGateway gateway,
            PaymentCompensation compensation, ChatLog chatLog, NotificationService notifications, AppProperties properties, Clock clock) {
        this.access = access;
        this.payments = payments;
        this.requests = requests;
        this.gateway = gateway;
        this.compensation = compensation;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 한 사람은 한 번만 서명한다. typedName이 있으면 이름 입력 서명, 없으면 손으로 쓴 획이다. 양측이 모두 서명하면 결제 대기가 되고 의뢰인에게
     * 결제를 알린다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void agree(long contractId, long userId, AgreeRequest request) {
        Contract contract = access.locked(contractId, userId);
        User me = ContractAccess.self(contract, userId);
        User other = ContractAccess.counterpart(contract, userId);
        if (!other.isActive()) {
            throw BusinessException.conflict("상대가 탈퇴해 계약을 진행할 수 없습니다.");
        }
        Signature signature = request.typedName() != null
                ? Signature.typed(request.typedName(), me.getNickname())
                : Signature.drawn(request.strokes());
        contract.agree(userId, signature, LocalDateTime.now(clock));
        String link = link(contract);
        if (contract.getStatus() == ContractStatus.PENDING_PAYMENT) {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 서명했습니다. 양측이 서명해 의뢰인이 결제하면 계약이 시작됩니다."
                    .formatted(me.getNickname()), userId);
            String message = other.getId().equals(contract.getClient().getId())
                    ? "양측이 '%s' 계약서에 서명했습니다. 결제하면 계약이 시작됩니다.".formatted(contract.getTitle())
                    : "%s님도 '%s' 계약서에 서명했습니다. 의뢰인의 결제를 기다립니다.".formatted(me.getNickname(), contract.getTitle());
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED, message, link);
        } else {
            chatLog.system(contract.getRoom(), "%s님이 계약서에 서명했습니다.".formatted(me.getNickname()), userId);
            notifications.notify(other.getId(), NotificationType.CONTRACT_AGREED,
                    "%s님이 '%s' 계약서에 서명했습니다. 계약서를 확인하고 서명해 주세요.".formatted(me.getNickname(), contract.getTitle()), link);
        }
    }

    /** 결제 전(DRAFT, PENDING_PAYMENT) 계약만 어느 쪽이든 취소한다. 견적은 수락된 채로 남고, 제작자는 새 견적을 보낼 수 있다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(long contractId, long userId) {
        Contract contract = access.locked(contractId, userId);
        User me = ContractAccess.self(contract, userId);
        User other = ContractAccess.counterpart(contract, userId);
        contract.cancel();
        chatLog.system(contract.getRoom(), "%s님이 계약을 취소했습니다.".formatted(me.getNickname()), userId);
        if (other.isActive()) {
            notifications.notify(other.getId(), NotificationType.CONTRACT_CANCELLED,
                    "%s님이 '%s' 계약을 취소했습니다.".formatted(me.getNickname(), contract.getTitle()), link(contract));
        }
    }

    /**
     * 의뢰인이 확인 창에서 결제한다(모의 결제). 수수료율은 결제 시점의 값(app.fee.outsourcing)을 저장하고, 요청은 MATCHED가 된다.
     * 보관 금액은 저장하지 않는다(Contract.heldAmount). 트랜잭션 밖에서 불러야 한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void pay(long contractId, long clientId) {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();
        if (isolation == null || isolation != Connection.TRANSACTION_READ_COMMITTED) {
            throw new IllegalStateException("ContractService.pay must start its own READ COMMITTED transaction");
        }
        Contract contract = access.locked(contractId, clientId);
        if (contract.getClient().getId() != clientId) {
            throw BusinessException.forbidden("의뢰인만 결제할 수 있습니다.");
        }
        if (contract.getStatus() != ContractStatus.PENDING_PAYMENT) {
            throw BusinessException.conflict(switch (contract.getStatus()) {
                case DRAFT -> "양측이 계약서에 서명해야 결제할 수 있습니다.";
                case IN_PROGRESS, COMPLETED -> "이미 결제한 계약입니다.";
                case CANCELLED -> "취소된 계약입니다.";
                case PENDING_PAYMENT -> throw new IllegalStateException();
            });
        }
        if (!contract.getSeller().isActive()) {
            throw BusinessException.conflict("제작자가 탈퇴해 결제할 수 없습니다.");
        }

        PaymentCompensation.requireFeeRate(properties.fee().outsourcing(), "app.fee.outsourcing");
        LocalDateTime now = LocalDateTime.now(clock);
        String key = "contract-" + contract.getId();
        PaymentResult result = gateway.confirm(new PaymentRequest(key, contract.getTotal()));
        compensation.cancelIfRolledBack(result.transactionId(), contract.getTotal(), key);
        contract.markPaid(properties.fee().outsourcing(), now);
        payments.save(Payment.forContract(contract, result.method(), result.gateway(), result.transactionId(), now));
        if (contract.getRequest() != null) {
            requests.markMatched(contract.getRequest().getId(), now);
        }
        chatLog.system(contract.getRoom(), "결제가 끝나 계약이 시작되었습니다. 대금(%s)은 단계를 승인할 때까지 보관됩니다."
                .formatted(OutsourcingLabels.won(contract.getTotal())), clientId);
        notifications.notify(contract.getSeller().getId(), NotificationType.CONTRACT_PAID,
                "%s님이 '%s' 계약을 결제했습니다. 첫 단계를 시작해 주세요.".formatted(contract.getClient().getNickname(), contract.getTitle()),
                link(contract));
        // 제약 위반 같은 SQL 오류를 트랜잭션 본문에서 확정한다. 남는 불확실성은 COMMIT 자체의 실패뿐이다.
        payments.flush();
    }

    static String link(Contract contract) {
        return "/contracts/" + contract.getId();
    }
}
