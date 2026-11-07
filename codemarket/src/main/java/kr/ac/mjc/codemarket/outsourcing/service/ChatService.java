package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.file.repository.StoredFileRepository;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatRequests.SendRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 메시지(스펙 7.5). 대화 당사자만 읽고 쓴다(ChatAccess). 메시지는 2,000자까지이고 수정과 삭제는 없다.
 * 결제가 끝난 계약이 없는 방에서는 저장하기 전에 연락처를 가리고 masked를 표시한다. 원문은 저장하지 않는다.
 * 탈퇴한 상대에게는 보낼 수 없다(스펙 6.4).
 */
@Service
public class ChatService {

    private final ChatAccess access;
    private final MessageRepository messages;
    private final ContractRepository contracts;
    private final StoredFileRepository files;
    private final ChatLog chatLog;
    private final MessageViews views;

    public ChatService(ChatAccess access, MessageRepository messages, ContractRepository contracts, StoredFileRepository files,
            ChatLog chatLog, MessageViews views) {
        this.access = access;
        this.messages = messages;
        this.contracts = contracts;
        this.files = files;
        this.chatLog = chatLog;
        this.views = views;
    }

    /** after가 0이면 최근 300개, 아니면 그 뒤에 온 메시지를 300개까지. 모두 오래된 것부터다. */
    @Transactional(readOnly = true)
    public List<MessageView> messages(long roomId, long viewerId, long after) {
        access.room(roomId, viewerId);
        List<Message> found = after > 0
                ? messages.findTop300ByRoomIdAndIdGreaterThanOrderByIdAsc(roomId, after)
                : messages.findTop300ByRoomIdOrderByIdDesc(roomId).reversed();
        return found.stream().map(message -> views.of(message, viewerId)).toList();
    }

    /** 방 행을 먼저 잠그므로 같은 방에 동시에 보내도 줄을 선다(교착 없이, 메시지 id 순서가 커밋 순서와 같다). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MessageView send(long roomId, long senderId, SendRequest request) {
        ChatRoom room = access.lockedRoom(roomId, senderId);
        if (!ChatAccess.counterpart(room, senderId).isActive()) {
            throw BusinessException.conflict("탈퇴한 회원에게는 메시지를 보낼 수 없습니다.");
        }
        User sender = ChatAccess.self(room, senderId);
        String body = request.body() == null ? "" : request.body().strip();
        Message message;
        if (request.fileId() != null) {
            if (!body.isEmpty()) {
                throw BusinessException.badRequest("메시지와 파일은 따로 보내 주세요.");
            }
            message = Message.file(room, sender, attachable(request.fileId(), senderId));
        } else if (body.isEmpty()) {
            throw BusinessException.badRequest("메시지를 입력해 주세요.");
        } else if (contracts.existsByRoomIdAndStatusIn(roomId, ContractStatus.PAID)) {
            message = Message.text(room, sender, body, false);
        } else {
            ContactMasker.Result masked = ContactMasker.mask(body);
            message = Message.text(room, sender, masked.text(), masked.masked());
        }
        return views.of(chatLog.post(message, senderId), senderId);
    }

    /** lastMessageId까지 읽은 것으로 남긴다. 방에 없는 큰 id를 보내도 방의 마지막 메시지까지만 움직인다. */
    @Transactional
    public void markRead(long roomId, long viewerId, long lastMessageId) {
        ChatRoom room = access.room(roomId, viewerId);
        long upTo = Math.min(lastMessageId, messages.findMaxIdByRoomId(roomId).orElse(0L));
        if (upTo > 0) {
            chatLog.markRead(room, viewerId, upTo);
        }
    }

    /** 내가 올린 비공개 파일만 보낼 수 있다. 공개 이미지(스크린샷, 프로필)나 남의 파일은 받지 않는다. */
    private StoredFile attachable(long fileId, long senderId) {
        return files.findById(fileId)
                .filter(file -> file.getOwner().getId() == senderId && !file.isPublicFile())
                .orElseThrow(() -> BusinessException.badRequest("보낼 수 없는 파일입니다. 다시 올려 주세요."));
    }
}
