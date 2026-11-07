package kr.ac.mjc.codemarket.outsourcing.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.RoomOpened;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 요청 없이 여는 문의 방(스펙 7.5 "상품 상세와 프로필의 문의하기는 요청 없이 채팅방만 연다").
 * 같은 의뢰인과 판매자 사이의 문의 방은 하나만 두고 다시 쓴다. request_id가 null이라 유일 키로 막을 수 없으므로
 * 의뢰인의 회원 행을 잠가 같은 사람의 동시 요청을 줄 세운다. READ COMMITTED라 잠금을 기다린 뒤에는 앞선 요청이 만든 방을 본다.
 */
@Service
public class ChatRoomService {

    private final ChatRoomRepository rooms;
    private final UserRepository users;
    private final ProductRepository products;
    private final OutsourcingTargets targets;
    private final ChatLog chatLog;

    public ChatRoomService(ChatRoomRepository rooms, UserRepository users, ProductRepository products, OutsourcingTargets targets,
            ChatLog chatLog) {
        this.rooms = rooms;
        this.users = users;
        this.products = products;
        this.targets = targets;
        this.chatLog = chatLog;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoomOpened openInquiry(long clientId, long sellerId, Long productId) {
        User client = users.findWithLockById(clientId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        SellerProfile seller = targets.activeSeller(sellerId);
        if (sellerId == clientId) {
            throw BusinessException.forbidden("본인에게는 문의할 수 없습니다.");
        }
        ChatRoom room = rooms.findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(clientId, sellerId).orElse(null);
        if (room == null) {
            room = rooms.save(new ChatRoom(client, seller.getUser(), null));
            chatLog.system(room, startNote(sellerId, productId), clientId);
        }
        return new RoomOpened(room.getId(), "/chat/" + room.getId());
    }

    /** 공개된 그 판매자의 상품에서 눌렀으면 상품 이름을 남겨 무엇을 묻는지 알 수 있게 한다. */
    private String startNote(long sellerId, Long productId) {
        if (productId == null) {
            return "문의로 대화를 시작했습니다.";
        }
        return products.findById(productId)
                .filter(p -> p.getSeller().getId() == sellerId && p.getStatus() == ProductStatus.PUBLISHED)
                .map(p -> "'%s' 상품 문의로 대화를 시작했습니다.".formatted(p.getTitle()))
                .orElse("문의로 대화를 시작했습니다.");
    }
}
