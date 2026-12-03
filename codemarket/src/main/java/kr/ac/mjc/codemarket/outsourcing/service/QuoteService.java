package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.Accepted;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.MilestoneItem;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.QuoteRequests.QuoteSent;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 견적과 계약서 만들기(스펙 7.5). 제작자가 견적을 보내면 그 방의 검토 중 견적은 SUPERSEDED가 되고, 의뢰인이 수락하면 표준 약관을 채운
 * 계약서(DRAFT)가 생긴다. 한 방에는 끝나지 않은 계약(DRAFT, PENDING_PAYMENT, IN_PROGRESS)을 하나만 둔다.
 * <p>
 * 같은 방의 보내기, 수락, 거절은 방 행을 잠가 줄을 세운다. READ COMMITTED라 잠금을 기다린 뒤에는 앞선 요청이 커밋한 견적 상태를 읽는다
 * (REPEATABLE READ면 잠금 전에 잡힌 스냅샷을 읽어, 이미 SUPERSEDED된 견적을 수락할 수 있다). 결제 전 방이면 견적의 글도 연락처를 가린다.
 */
@Service
public class QuoteService {

    private final ChatAccess access;
    private final ChatRoomRepository rooms;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final QuoteItems quoteItems;
    private final ContractTerms terms;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final Clock clock;

    public QuoteService(ChatAccess access, ChatRoomRepository rooms, QuoteRepository quotes, ContractRepository contracts,
            QuoteItems quoteItems, ContractTerms terms, ChatLog chatLog, NotificationService notifications, Clock clock) {
        this.access = access;
        this.rooms = rooms;
        this.quotes = quotes;
        this.contracts = contracts;
        this.quoteItems = quoteItems;
        this.terms = terms;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public QuoteSent send(long roomId, long sellerId, QuoteRequest request) {
        ChatRoom room = access.lockedRoom(roomId, sellerId);
        if (room.getSeller().getId() != sellerId) {
            throw BusinessException.forbidden("제작자만 견적을 보낼 수 있습니다.");
        }
        if (!room.getClient().isActive()) {
            throw BusinessException.conflict("탈퇴한 회원에게는 견적을 보낼 수 없습니다.");
        }
        if (contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.OPEN)) {
            throw BusinessException.conflict("끝나지 않은 계약이 있어 새 견적을 보낼 수 없습니다. 계약을 마치거나 취소한 뒤 보내 주세요.");
        }
        boolean masking = !contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.PAID);
        LocalDate today = LocalDate.now(clock);
        List<QuoteMilestone> items = request.milestones().stream().map(item -> milestone(item, today, masking)).toList();
        QuoteMilestone.validate(items, request.total());

        quotes.findByRoomIdAndStatus(roomId, QuoteStatus.SENT).forEach(Quote::supersede);
        Quote quote = quotes.save(new Quote(room, room.getSeller(), request.total(), quoteItems.write(items), request.revisionLimit(),
                text(request.deliverables(), masking)));
        chatLog.post(Message.quote(room, room.getSeller(), quote), sellerId);
        notifications.notify(room.getClient().getId(), NotificationType.QUOTE_RECEIVED,
                "%s님이 견적을 보냈습니다. (%s)".formatted(room.getSeller().getNickname(), OutsourcingLabels.won(request.total())),
                "/chat/" + roomId);
        return new QuoteSent(quote.getId());
    }

    /** 수락하면 견적은 ACCEPTED, 표준 약관을 채운 계약서는 DRAFT가 된다. 양측이 계약 화면에서 동의해야 결제할 수 있다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Accepted accept(long quoteId, long clientId) {
        Quote quote = lockedQuote(quoteId, clientId);
        ChatRoom room = quote.getRoom();
        requireClient(room, clientId, "의뢰인만 견적을 수락할 수 있습니다.");
        requireSent(quote);
        if (quote.getSeller().getId().longValue() != room.getSeller().getId().longValue()) {
            throw BusinessException.conflict("이 대화의 제작자가 보낸 견적이 아닙니다.");
        }
        if (!room.getSeller().isActive()) {
            throw BusinessException.conflict("탈퇴한 제작자의 견적은 수락할 수 없습니다.");
        }
        if (contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.OPEN)) {
            throw BusinessException.conflict("끝나지 않은 계약이 있어 새 견적을 수락할 수 없습니다.");
        }
        quote.accept();

        List<QuoteMilestone> items = quoteItems.read(quote.getMilestones());
        User client = room.getClient();
        User seller = room.getSeller();
        String title = room.getRequest() != null ? room.getRequest().getTitle() : seller.getNickname() + "님과의 외주";
        String snapshot = terms.render(title, client.getNickname(), seller.getNickname(), quote.getTotal(), quote.getDeliverables(),
                quote.getRevisionLimit(), items);
        Contract contract = contracts.save(Contract.fromQuote(quote, room, title, snapshot, items));
        chatLog.post(Message.contract(room, contract), clientId);
        notifications.notify(seller.getId(), NotificationType.QUOTE_ACCEPTED,
                "%s님이 견적을 수락했습니다. 계약서를 확인하고 서명해 주세요.".formatted(client.getNickname()), "/contracts/" + contract.getId());
        return new Accepted(contract.getId(), "/contracts/" + contract.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void decline(long quoteId, long clientId) {
        Quote quote = lockedQuote(quoteId, clientId);
        ChatRoom room = quote.getRoom();
        requireClient(room, clientId, "의뢰인만 견적을 거절할 수 있습니다.");
        requireSent(quote);
        quote.decline();
        chatLog.system(room, "%s님이 견적을 거절했습니다.".formatted(room.getClient().getNickname()), clientId);
    }

    /** 방을 먼저 잠그고 견적을 읽는다. 대화 당사자가 아니면 견적이 있는지 알리지 않는다(404). */
    private Quote lockedQuote(long quoteId, long viewerId) {
        Long roomId = quotes.findRoomIdById(quoteId).orElseThrow(QuoteService::quoteNotFound);
        rooms.findWithLockById(roomId).filter(room -> room.isMember(viewerId)).orElseThrow(QuoteService::quoteNotFound);
        return quotes.findById(quoteId).orElseThrow(QuoteService::quoteNotFound);
    }

    private static void requireClient(ChatRoom room, long userId, String message) {
        if (room.getClient().getId() != userId) {
            throw BusinessException.forbidden(message);
        }
    }

    private static void requireSent(Quote quote) {
        switch (quote.getStatus()) {
            case SENT -> {
            }
            case SUPERSEDED -> throw BusinessException.conflict("새 견적이 와서 이 견적은 더 쓸 수 없습니다. 최근 견적을 확인해 주세요.");
            case ACCEPTED -> throw BusinessException.conflict("이미 수락한 견적입니다.");
            case DECLINED -> throw BusinessException.conflict("이미 거절한 견적입니다.");
        }
    }

    private static QuoteMilestone milestone(MilestoneItem item, LocalDate today, boolean masking) {
        if (item.dueDate() != null && item.dueDate().isBefore(today)) {
            throw BusinessException.badRequest("마일스톤 기한은 오늘이나 그 뒤로 골라 주세요.");
        }
        return new QuoteMilestone(text(item.title(), masking), text(item.description(), masking), item.amount(), item.dueDate());
    }

    private static String text(String value, boolean masking) {
        return masking && value != null ? ContactMasker.mask(value).text() : value;
    }

    private static BusinessException quoteNotFound() {
        return BusinessException.notFound("견적을 찾을 수 없습니다.");
    }
}
