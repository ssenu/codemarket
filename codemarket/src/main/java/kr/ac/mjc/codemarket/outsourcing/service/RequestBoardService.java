package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.ProposalRequests.ProposalSent;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 요청의 제안, 제안 고르기, 요청 마감(스펙 7.5). 판매자는 요청마다 제안 하나를 보낸다(proposal 유일 키).
 * 의뢰인이 제안을 고르면 그 제작자와의 채팅방이 열린다. 여러 제안을 고를 수 있고, 같은 제안을 다시 고르면 같은 방을 돌려준다.
 * 제안, 고르기, 마감은 요청 행을 잠그고 READ COMMITTED로 실행해, 동시에 눌러도 방이 하나만 생기고 상태를 덮어쓰지 않으며
 * 마감된 요청에 제안이 들어가지 않는다.
 * 제안 메시지는 계약 전이라 연락처를 가려 저장한다.
 */
@Service
public class RequestBoardService {

    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final ChatRoomRepository rooms;
    private final OutsourcingTargets targets;
    private final ChatLog chatLog;
    private final NotificationService notifications;

    public RequestBoardService(OutsourcingRequestRepository requests, ProposalRepository proposals, ChatRoomRepository rooms,
            OutsourcingTargets targets, ChatLog chatLog, NotificationService notifications) {
        this.requests = requests;
        this.proposals = proposals;
        this.rooms = rooms;
        this.targets = targets;
        this.chatLog = chatLog;
        this.notifications = notifications;
    }

    /**
     * 요청 행을 잠그고 시작한다. 마감(close)이나 같은 판매자의 다른 제안과 줄을 서므로, 기다린 뒤에는 커밋된 상태를 본다:
     * 마감된 요청이면 409이고 알림을 보내지 않으며, 먼저 들어간 제안이 있으면 "이미 이 요청에 제안했습니다."다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProposalSent propose(long requestId, long sellerId, ProposalRequest form) {
        OutsourcingRequest request = requests.findWithLockById(requestId)
                .filter(r -> r.isPublicRequest() || r.getClient().getId() == sellerId || r.getTargetSeller().getId() == sellerId)
                .orElseThrow(() -> BusinessException.notFound("요청을 찾을 수 없습니다."));
        // 판매자가 아니거나 탈퇴한 회원은 본인 상태의 문제라 404가 아니라 403이다.
        SellerProfile profile = targets.findActiveSeller(sellerId)
                .orElseThrow(() -> BusinessException.forbidden("판매자만 제안할 수 있습니다. 내 정보의 설정에서 판매자로 등록해 주세요."));
        if (!profile.isOutsourcingAvailable()) {
            throw BusinessException.forbidden("외주 받기를 켠 판매자만 제안할 수 있습니다. 내 정보의 설정에서 켜 주세요.");
        }
        if (proposals.existsByRequestIdAndSellerId(requestId, sellerId)) {
            throw BusinessException.conflict("이미 이 요청에 제안했습니다.");
        }
        User seller = profile.getUser();
        // 본인 요청(403), 공개 요청이 아니거나 모집이 끝난 요청(409)은 Proposal이 거절한다.
        Proposal proposal = proposals.saveAndFlush(new Proposal(request, seller, form.price(), ContactMasker.mask(form.message()).text()));
        notifications.notify(request.getClient().getId(), NotificationType.PROPOSAL_RECEIVED,
                "'%s' 요청에 새 제안이 왔습니다. (%s님, %s)".formatted(request.getTitle(), seller.getNickname(),
                        OutsourcingLabels.won(form.price())), "/outsourcing/" + requestId);
        return new ProposalSent(proposal.getId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoomOpened select(long proposalId, long clientId) {
        Long requestId = proposals.findRequestIdById(proposalId).orElseThrow(RequestBoardService::proposalNotFound);
        OutsourcingRequest request = requests.findWithLockById(requestId).orElseThrow(RequestBoardService::proposalNotFound);
        Proposal proposal = proposals.findById(proposalId).orElseThrow(RequestBoardService::proposalNotFound);
        User seller = proposal.getSeller();
        if (request.getClient().getId() != clientId) {
            if (seller.getId() == clientId) {
                throw BusinessException.forbidden("의뢰인만 제안을 고를 수 있습니다.");
            }
            throw proposalNotFound();
        }
        ChatRoom room = rooms.findFirstByRequestIdAndSellerIdOrderByIdAsc(requestId, seller.getId()).orElse(null);
        if (proposal.getStatus() == ProposalStatus.SELECTED && room != null) {
            return new RoomOpened(room.getId(), "/chat/" + room.getId());
        }
        if (request.getStatus() == RequestStatus.CLOSED) {
            throw BusinessException.conflict("마감된 요청입니다.");
        }
        if (!seller.isActive()) {
            throw BusinessException.conflict("탈퇴한 회원의 제안은 고를 수 없습니다.");
        }
        proposal.select();
        if (room == null) {
            room = rooms.save(new ChatRoom(request.getClient(), seller, request));
            chatLog.system(room, "%s님이 '%s' 요청에서 %s님의 제안(%s)을 골랐습니다.".formatted(request.getClient().getNickname(),
                    request.getTitle(), seller.getNickname(), OutsourcingLabels.won(proposal.getPrice())), clientId);
        }
        notifications.notify(seller.getId(), NotificationType.PROPOSAL_SELECTED,
                "%s님이 '%s' 요청에서 제안을 골랐습니다. 채팅에서 견적을 보내 주세요.".formatted(request.getClient().getNickname(),
                        request.getTitle()), "/chat/" + room.getId());
        return new RoomOpened(room.getId(), "/chat/" + room.getId());
    }

    /** 의뢰인은 언제든 요청을 마감한다. 진행 중인 대화와 계약에는 영향이 없고, 새 제안과 제안 고르기만 막는다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void close(long requestId, long clientId) {
        OutsourcingRequest request = requests.findWithLockById(requestId).orElseThrow(() -> BusinessException.notFound("요청을 찾을 수 없습니다."));
        if (request.getClient().getId() != clientId) {
            boolean target = !request.isPublicRequest() && request.getTargetSeller().getId() == clientId;
            if (request.isPublicRequest() || target) {
                throw BusinessException.forbidden("의뢰인만 요청을 마감할 수 있습니다.");
            }
            throw BusinessException.notFound("요청을 찾을 수 없습니다.");
        }
        request.close();
    }

    private static BusinessException proposalNotFound() {
        return BusinessException.notFound("제안을 찾을 수 없습니다.");
    }
}
