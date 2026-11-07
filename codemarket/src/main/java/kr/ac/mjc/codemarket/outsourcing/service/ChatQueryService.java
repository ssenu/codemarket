package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.ContractInfo;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.RequestInfo;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.Room;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage.RoomRow;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository.RoomUnread;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 화면(O03)의 대화 목록과 고른 방. 대화 목록은 최근 메시지 순으로 100개까지 보인다.
 * 안 읽은 수는 chat_room의 마지막 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지 수다(스펙 7.5).
 */
@Service
public class ChatQueryService {

    private static final int MAX_ROOMS = 100;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final ChatAccess access;
    private final ChatRoomRepository rooms;
    private final MessageRepository messages;
    private final ContractRepository contracts;
    private final Clock clock;

    public ChatQueryService(ChatAccess access, ChatRoomRepository rooms, MessageRepository messages, ContractRepository contracts,
            Clock clock) {
        this.access = access;
        this.rooms = rooms;
        this.messages = messages;
        this.contracts = contracts;
        this.clock = clock;
    }

    /** roomId가 null이면 목록만 보인다. 남의 방이면 404다. */
    @Transactional(readOnly = true)
    public ChatPage page(long viewerId, Long roomId) {
        ChatRoom current = roomId == null ? null : access.room(roomId, viewerId);
        List<ChatRoom> mine = new ArrayList<>(rooms.findForMember(viewerId, PageRequest.of(0, MAX_ROOMS)));
        if (current != null && mine.stream().noneMatch(room -> room.getId().equals(current.getId()))) {
            mine.add(current);
        }
        List<Long> ids = mine.stream().map(ChatRoom::getId).toList();
        Map<Long, Message> latest = new HashMap<>();
        Map<Long, Long> unread = new HashMap<>();
        Map<Long, Contract> contractByRoom = new HashMap<>();
        if (!ids.isEmpty()) {
            messages.findLatestInRooms(ids).forEach(message -> latest.put(message.getRoom().getId(), message));
            for (RoomUnread row : messages.countUnread(ids, viewerId)) {
                unread.put(row.getRoomId(), row.getUnread().longValue());
            }
            contracts.findByRoomIdInAndStatusNotOrderByIdDesc(ids, ContractStatus.CANCELLED)
                    .forEach(contract -> contractByRoom.putIfAbsent(contract.getRoom().getId(), contract));
        }
        List<RoomRow> rows = mine.stream()
                .map(room -> row(room, viewerId, latest.get(room.getId()), unread.getOrDefault(room.getId(), 0L),
                        contractByRoom.get(room.getId()), current != null && room.getId().equals(current.getId())))
                .toList();
        long unreadTotal = unread.values().stream().mapToLong(Long::longValue).sum();
        return new ChatPage(rows, unreadTotal, current == null ? null : room(current, viewerId, contractByRoom.get(current.getId())));
    }

    private RoomRow row(ChatRoom room, long viewerId, Message latest, long unread, Contract contract, boolean active) {
        User other = ChatAccess.counterpart(room, viewerId);
        String badge;
        String badgeClass;
        if (contract != null) {
            badge = contract.getTitle() + " · " + OutsourcingLabels.contractStatus(contract.getStatus());
            badgeClass = OutsourcingLabels.contractBadge(contract.getStatus());
        } else if (room.getRequest() != null) {
            badge = room.getRequest().getTitle() + " · 협의 중";
            badgeClass = "badge-gray";
        } else {
            badge = "문의";
            badgeClass = "badge-gray";
        }
        LocalDateTime at = room.getLastMessageAt() != null ? room.getLastMessageAt() : room.getCreatedAt();
        return new RoomRow(room.getId(), other.getNickname(), SellerCard.initialOf(other.getNickname()), preview(latest), when(at),
                unread, badge, badgeClass, active);
    }

    private Room room(ChatRoom room, long viewerId, Contract contract) {
        User other = ChatAccess.counterpart(room, viewerId);
        boolean viewerIsSeller = room.getSeller().getId() == viewerId;
        Long profile = !viewerIsSeller && other.isActive() ? other.getId() : null;
        OutsourcingRequest request = room.getRequest();
        String subtitle = request != null ? "요청 · " + request.getTitle() : "문의";
        boolean masking = !contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.PAID);
        boolean canQuote = viewerIsSeller && other.isActive() && !contracts.existsByRoomIdAndStatusIn(room.getId(), ContractStatus.OPEN);
        RequestInfo requestInfo = request == null ? null
                : new RequestInfo(request.getId(), request.getTitle(), request.getBody(), request.getPlatform().getLabel(),
                        OutsourcingLabels.budget(request.getBudgetMin(), request.getBudgetMax()),
                        request.getDueDate() == null ? null : request.getDueDate().toString(),
                        OutsourcingLabels.requestStatus(request.getStatus()));
        return new Room(room.getId(), other.getNickname(), SellerCard.initialOf(other.getNickname()), profile, subtitle, other.isActive(),
                masking, viewerIsSeller, canQuote, requestInfo, contract == null ? null : contractInfo(contract));
    }

    static ContractInfo contractInfo(Contract contract) {
        int count = contract.getMilestones().size();
        int approved = (int) contract.getMilestones().stream().filter(m -> m.getStatus() == MilestoneStatus.APPROVED).count();
        long paidOut = contract.paidOutAmount();
        int percent = contract.getTotal() == 0 ? 0 : (int) (paidOut * 100 / contract.getTotal());
        return new ContractInfo(contract.getId(), contract.getTitle(), OutsourcingLabels.contractStatus(contract.getStatus()),
                OutsourcingLabels.contractBadge(contract.getStatus()), approved, count, percent, contract.getTotal(), paidOut,
                contract.heldAmount(), "/contracts/" + contract.getId());
    }

    private static String preview(Message latest) {
        if (latest == null) {
            return "";
        }
        return switch (latest.getType()) {
            case TEXT, SYSTEM -> latest.getBody();
            case FILE -> "📎 " + latest.getBody();
            case QUOTE -> "📋 견적을 보냈습니다.";
            case CONTRACT -> "📄 계약서가 만들어졌습니다.";
            case DELIVERY -> "📦 납품했습니다.";
        };
    }

    private String when(LocalDateTime at) {
        return at.toLocalDate().equals(LocalDate.now(clock)) ? at.format(MessageViews.TIME) : at.format(DAY);
    }
}
