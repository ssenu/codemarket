package kr.ac.mjc.codemarket.outsourcing.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.Agreement;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.AutoApproval;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.DeliveryRow;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView.MilestoneRow;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Signature;
import kr.ac.mjc.codemarket.outsourcing.model.SignatureType;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 계약 화면(O04)의 값. 당사자만 본다(ContractAccess, 아니면 404). */
@Service
public class ContractQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm");
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM.dd");
    private static final DateTimeFormatter SHORT_TIME = DateTimeFormatter.ofPattern("MM.dd HH:mm");
    private static final DateTimeFormatter DEADLINE = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E) a h:mm", Locale.KOREAN);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final ContractAccess access;
    private final DeliveryRepository deliveries;
    private final MarkdownRenderer markdown;
    private final AppProperties properties;
    private final Clock clock;

    public ContractQueryService(ContractAccess access, DeliveryRepository deliveries, MarkdownRenderer markdown, AppProperties properties,
            Clock clock) {
        this.access = access;
        this.deliveries = deliveries;
        this.markdown = markdown;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ContractView page(long contractId, long viewerId) {
        Contract contract = access.viewable(contractId, viewerId);
        boolean client = contract.getClient().getId() == viewerId;
        User seller = contract.getSeller();
        User counterpart = ContractAccess.counterpart(contract, viewerId);
        ContractStatus status = contract.getStatus();
        boolean prePayment = status == ContractStatus.DRAFT || status == ContractStatus.PENDING_PAYMENT;
        LocalDateTime myAgreement = client ? contract.getClientAgreedAt() : contract.getSellerAgreedAt();

        List<Milestone> milestones = contract.getMilestones();
        Map<Long, List<Delivery>> byMilestone = deliveries.findByMilestoneContractIdOrderByIdAsc(contract.getId()).stream()
                .collect(Collectors.groupingBy(delivery -> delivery.getMilestone().getId()));
        List<MilestoneRow> rows = milestones.stream()
                .map(m -> row(m, byMilestone.getOrDefault(m.getId(), List.of()), client, status == ContractStatus.IN_PROGRESS))
                .toList();
        int approved = (int) milestones.stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        LocalDate finalDue = milestones.stream().map(Milestone::getDueDate).filter(Objects::nonNull).max(LocalDate::compareTo).orElse(null);
        BigDecimal feeRate = contract.getFeeRate() != null ? contract.getFeeRate() : properties.fee().outsourcing();
        LocalDateTime dated = contract.getPaidAt() != null ? contract.getPaidAt() : contract.getCreatedAt();

        return new ContractView(contract.getId(), contract.getTitle(), status.name(), OutsourcingLabels.contractStatus(status),
                OutsourcingLabels.contractBadge(status), client, contract.getClient().getNickname(), seller.getNickname(),
                seller.isActive() ? seller.getId() : null, dated.format(DATE), contract.getRoom().getId(),
                prePayment, agreement("의뢰인", contract.getClient(), contract.getClientAgreedAt(), contract.getClientSignature()),
                agreement("제작자", seller, contract.getSellerAgreedAt(), contract.getSellerSignature()),
                status == ContractStatus.DRAFT && myAgreement == null && counterpart.isActive(),
                client && status == ContractStatus.PENDING_PAYMENT && seller.isActive(), prePayment,
                contract.getPaidAt() != null, contract.getPaidAt() == null ? null : contract.getPaidAt().format(DATE),
                contract.getTotal(), paidOut, contract.heldAmount(), approved, milestones.size(),
                contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal()),
                finalDue == null ? null : finalDue.format(DATE), autoApproval(milestones), rows,
                contract.getRevisionLimit(), contract.getQuote().getDeliverables(),
                feeRate.movePointRight(2).stripTrailingZeros().toPlainString() + "%", markdown.render(contract.getTermsSnapshot()));
    }

    private static Agreement agreement(String role, User user, LocalDateTime at, Signature signature) {
        boolean drawn = signature != null && signature.getType() == SignatureType.DRAWN;
        boolean typed = signature != null && signature.getType() == SignatureType.TYPED;
        return new Agreement(role, user.getNickname(), at == null ? null : at.format(DATE_TIME),
                drawn ? signature.getData() : null, typed ? signature.getData() : null);
    }

    /** 승인을 기다리는 첫 단계. 납품 후 7일이 지나면 자동 처리 작업이 승인한다. */
    private AutoApproval autoApproval(List<Milestone> milestones) {
        LocalDateTime now = LocalDateTime.now(clock);
        return milestones.stream()
                .filter(m -> m.getStatus() == MilestoneStatus.DELIVERED)
                .findFirst()
                .map(m -> {
                    LocalDateTime deadline = m.getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER);
                    long hours = Math.max(0, Duration.between(now, deadline).toHours());
                    return new AutoApproval(m.getSeq(), m.getTitle(), deadline.format(DEADLINE), (hours + 23) / 24);
                })
                .orElse(null);
    }

    private static MilestoneRow row(Milestone m, List<Delivery> delivered, boolean client, boolean contractInProgress) {
        MilestoneStatus status = m.getStatus();
        String stepClass = switch (status) {
            case APPROVED -> "done";
            case IN_PROGRESS, DELIVERED, REVISION_REQUESTED -> "current";
            case PENDING -> "";
        };
        List<DeliveryRow> rows = delivered.stream()
                .map(d -> new DeliveryRow(d.getCreatedAt().format(SHORT_TIME), d.getNote(),
                        d.getLink() != null && WEB_URL.matcher(d.getLink()).matches() ? d.getLink() : null,
                        d.getFile() == null ? null : MessageViews.file(d.getFile()), d.getRevisionReason()))
                .toList();
        List<String> schedule = new ArrayList<>();
        if (m.getDueDate() != null) {
            schedule.add("기한 " + m.getDueDate().format(SHORT));
        }
        if (m.getDeliveredAt() != null) {
            schedule.add("납품 " + m.getDeliveredAt().format(SHORT));
        }
        if (m.getApprovedAt() != null) {
            schedule.add((m.isAutoApproved() ? "자동 승인 " : "승인 ") + m.getApprovedAt().format(SHORT));
        }
        boolean seller = !client;
        return new MilestoneRow(m.getId(), m.getSeq(), m.getTitle(), m.getDescription(), m.getAmount(), String.join(" · ", schedule),
                status.name(), OutsourcingLabels.milestoneStatus(status), OutsourcingLabels.milestoneBadge(status), stepClass,
                m.isAutoApproved(), rows,
                contractInProgress && seller && status == MilestoneStatus.IN_PROGRESS,
                contractInProgress && seller && status == MilestoneStatus.REVISION_REQUESTED,
                contractInProgress && client && status == MilestoneStatus.DELIVERED,
                contractInProgress && client && status == MilestoneStatus.DELIVERED);
    }
}
