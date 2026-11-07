package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.ContractCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.ProposalCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MyOutsourcing.RequestCard;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository.RequestProposals;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 정보(U01)의 내 외주 탭. 계약 카드에는 지금 누가 무엇을 해야 하는지("결제 필요", "승인 대기 · D-3")를 함께 보인다. */
@Service
public class MyOutsourcingService {

    private static final int MAX = 50;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final ContractRepository contracts;
    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final Clock clock;

    public MyOutsourcingService(ContractRepository contracts, OutsourcingRequestRepository requests, ProposalRepository proposals,
            Clock clock) {
        this.contracts = contracts;
        this.requests = requests;
        this.proposals = proposals;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public MyOutsourcing mine(long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<ContractCard> contractCards = contracts.findForParty(userId, PageRequest.of(0, MAX)).stream()
                .map(contract -> card(contract, contract.getClient().getId() == userId, now))
                .toList();

        List<OutsourcingRequest> mine = requests.findTop50ByClientIdOrderByIdDesc(userId);
        Map<Long, Long> counts = new HashMap<>();
        if (!mine.isEmpty()) {
            for (RequestProposals row : proposals.countByRequestIds(mine.stream().map(OutsourcingRequest::getId).toList())) {
                counts.put(row.getRequestId(), row.getProposals().longValue());
            }
        }
        List<RequestCard> requestCards = mine.stream()
                .map(r -> new RequestCard(r.getId(), r.getTitle(), r.isPublicRequest() ? "공개 요청" : "지정 요청",
                        OutsourcingLabels.requestStatus(r.getStatus()), OutsourcingLabels.requestBadge(r.getStatus()),
                        r.getCreatedAt().format(DATE), OutsourcingLabels.budget(r.getBudgetMin(), r.getBudgetMax()),
                        r.getDueDate() == null ? null : r.getDueDate().format(DATE), r.getPlatform().getLabel(),
                        counts.getOrDefault(r.getId(), 0L), r.isPublicRequest()))
                .toList();

        List<ProposalCard> proposalCards = proposals.findTop50BySellerIdOrderByIdDesc(userId).stream()
                .map(p -> new ProposalCard(p.getRequest().getId(), p.getRequest().getTitle(), p.getPrice(),
                        p.getStatus() == ProposalStatus.SELECTED ? "선택됨" : "검토 중",
                        p.getStatus() == ProposalStatus.SELECTED ? "badge-success" : "badge-gray", p.getCreatedAt().format(DATE)))
                .toList();
        return new MyOutsourcing(contractCards, requestCards, proposalCards);
    }

    private static ContractCard card(Contract contract, boolean client, LocalDateTime now) {
        List<Milestone> milestones = contract.getMilestones();
        int approved = (int) milestones.stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        String[] note = note(contract, client, now);
        return new ContractCard(contract.getId(), contract.getTitle(), client ? "의뢰" : "제작",
                (client ? contract.getSeller() : contract.getClient()).getNickname(),
                OutsourcingLabels.contractStatus(contract.getStatus()), OutsourcingLabels.contractBadge(contract.getStatus()),
                contract.getTotal(), approved, milestones.size(), contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal()),
                note[0], note[1], contract.getRoom().getId());
    }

    /** {문구, 배지}. 내 차례면 badge-warning이다. 끝난 계약은 상태 배지로 충분하므로 {null, null}이다. */
    private static String[] note(Contract contract, boolean client, LocalDateTime now) {
        return switch (contract.getStatus()) {
            case DRAFT -> (client ? contract.getClientAgreedAt() : contract.getSellerAgreedAt()) == null
                    ? new String[] {"계약서 동의 필요", "badge-warning"} : new String[] {"상대 동의 대기", "badge-gray"};
            case PENDING_PAYMENT -> client ? new String[] {"결제 필요", "badge-warning"} : new String[] {"결제 대기", "badge-gray"};
            case IN_PROGRESS -> inProgress(contract, client, now);
            case COMPLETED, CANCELLED -> new String[] {null, null};
        };
    }

    private static String[] inProgress(Contract contract, boolean client, LocalDateTime now) {
        Optional<Milestone> delivered = first(contract, MilestoneStatus.DELIVERED);
        if (delivered.isPresent()) {
            if (!client) {
                return new String[] {"의뢰인 확인 중", "badge-gray"};
            }
            LocalDateTime deadline = delivered.get().getDeliveredAt().plus(ContractService.AUTO_APPROVE_AFTER);
            long hours = Math.max(0, Duration.between(now, deadline).toHours());
            return new String[] {"승인 대기 · D-" + (hours + 23) / 24, "badge-warning"};
        }
        Optional<Milestone> revision = first(contract, MilestoneStatus.REVISION_REQUESTED);
        if (revision.isPresent()) {
            return client ? new String[] {"수정 중", "badge-gray"} : new String[] {"수정 요청됨", "badge-danger"};
        }
        return first(contract, MilestoneStatus.IN_PROGRESS)
                .map(m -> new String[] {m.getSeq() + "단계 진행 중", "badge-primary"})
                .orElse(new String[] {"진행 중", "badge-primary"});
    }

    private static Optional<Milestone> first(Contract contract, MilestoneStatus status) {
        return contract.getMilestones().stream().filter(m -> m.getStatus() == status).findFirst();
    }
}
