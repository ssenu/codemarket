package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.Created;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 요청(스펙 7.5). 지정 요청은 요청과 채팅방을 함께 만들고 제작자에게 알린다. 공개 요청은 게시판에 올라가 제안을 받는다.
 * 요청 제목과 본문은 공개 게시판에도 보이고 계약 전이므로 연락처를 가려 저장한다(ContactMasker).
 */
@Service
public class OutsourcingRequestService {

    private final OutsourcingRequestRepository requests;
    private final ChatRoomRepository rooms;
    private final UserRepository users;
    private final AiEstimateRepository estimates;
    private final AiEstimateQueryService aiQueries;
    private final OutsourcingTargets targets;
    private final ChatLog chatLog;
    private final NotificationService notifications;
    private final Clock clock;

    public OutsourcingRequestService(OutsourcingRequestRepository requests, ChatRoomRepository rooms, UserRepository users,
            AiEstimateRepository estimates, AiEstimateQueryService aiQueries, OutsourcingTargets targets, ChatLog chatLog,
            NotificationService notifications, Clock clock) {
        this.requests = requests;
        this.rooms = rooms;
        this.users = users;
        this.estimates = estimates;
        this.aiQueries = aiQueries;
        this.targets = targets;
        this.chatLog = chatLog;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * AI 견적을 붙이려면 그 견적을 읽을 수 있어야 한다: 본인 것이거나 이 세션에서 만든 견적(AiEstimateQueryService.prefill의 규칙, 아니면 404).
     * sessionEstimateIds는 AiSessionEstimates.ids(세션)이다.
     */
    @Transactional
    public Created create(long clientId, CreateRequest form, Collection<Long> sessionEstimateIds) {
        if (form.dueDate() != null && form.dueDate().isBefore(LocalDate.now(clock))) {
            throw BusinessException.badRequest("희망 마감일은 오늘이나 그 뒤로 골라 주세요.");
        }
        User target = form.targetSellerId() == null ? null : targets.receivable(form.targetSellerId(), clientId).getUser();
        AiEstimate estimate = null;
        if (form.aiEstimateId() != null) {
            aiQueries.prefill(form.aiEstimateId(), clientId, sessionEstimateIds);
            estimate = estimates.getReferenceById(form.aiEstimateId());
        }
        User client = users.findById(clientId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        OutsourcingRequest request = requests.save(new OutsourcingRequest(client, target, ContactMasker.mask(form.title()).text(),
                ContactMasker.mask(form.body()).text(), form.platform(), form.budgetMin(), form.budgetMax(), form.dueDate(), estimate));
        if (target == null) {
            return new Created(request.getId(), null, "/outsourcing/" + request.getId());
        }
        ChatRoom room = rooms.save(new ChatRoom(client, target, request));
        chatLog.system(room, "%s님이 외주를 요청했습니다: %s".formatted(client.getNickname(), request.getTitle()), clientId);
        notifications.notify(target.getId(), NotificationType.REQUEST_RECEIVED,
                "%s님이 '%s' 외주를 요청했습니다.".formatted(client.getNickname(), request.getTitle()), "/chat/" + room.getId());
        return new Created(request.getId(), room.getId(), "/chat/" + room.getId());
    }
}
