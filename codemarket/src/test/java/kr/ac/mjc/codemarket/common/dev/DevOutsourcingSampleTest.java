package kr.ac.mjc.codemarket.common.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.outsourcing.dto.ChatPage;
import kr.ac.mjc.codemarket.outsourcing.dto.ContractView;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.MessageType;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.model.SignatureType;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatQueryService;
import kr.ac.mjc.codemarket.outsourcing.service.ContractQueryService;
import kr.ac.mjc.codemarket.support.DatabaseCleaner;
import kr.ac.mjc.codemarket.support.MutableClock;
import kr.ac.mjc.codemarket.support.TestSupportConfig;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/** dev 샘플의 외주 이야기: 지정 요청에서 계약 진행까지의 채팅 기록, 표준 약관, 가려진 연락처, 문의 방, 공개 요청, 안 읽은 표시(스펙 14장). */
@SpringBootTest
@ActiveProfiles({"test", "dev"})
@Import(TestSupportConfig.class)
class DevOutsourcingSampleTest {

    @Autowired
    private DevDataLoader loader;
    @Autowired
    private DatabaseCleaner cleaner;
    @Autowired
    private MutableClock clock;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private UserRepository users;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ChatQueryService chats;
    @Autowired
    private ContractQueryService contractQueries;
    @Autowired
    private NotificationService notifications;

    private User minjun;
    private User seoyeon;

    @BeforeEach
    void loadFresh() throws Exception {
        cleaner.clean();
        clock.reset();
        loader.run(null);
        minjun = users.findByEmail("minjun@example.com").orElseThrow();
        seoyeon = users.findByEmail("seoyeon@example.com").orElseThrow();
    }

    @Test
    void theSampleContractTellsTheWholeStoryInTheChat() {
        Contract contract = contracts.findAll().getFirst();
        long roomId = tx.execute(status -> contracts.findById(contract.getId()).orElseThrow().getRoom().getId());

        List<MessageType> types = tx.execute(status -> messages.findTop300ByRoomIdOrderByIdDesc(roomId).reversed().stream()
                .map(m -> m.getType()).toList());
        assertThat(types).containsExactly(MessageType.SYSTEM, MessageType.TEXT, MessageType.TEXT, MessageType.TEXT, MessageType.TEXT,
                MessageType.QUOTE, MessageType.CONTRACT, MessageType.SYSTEM, MessageType.SYSTEM, MessageType.SYSTEM, MessageType.DELIVERY,
                MessageType.SYSTEM, MessageType.TEXT, MessageType.DELIVERY);
        List<String> masked = tx.execute(status -> messages.findTop300ByRoomIdOrderByIdDesc(roomId).stream().filter(m -> m.isMasked())
                .map(m -> m.getBody()).toList());
        assertThat(masked).containsExactly("자세한 건 전화로 얘기해도 될까요? 제 번호는 *** 입니다.");

        ContractView view = contractQueries.page(contract.getId(), minjun.getId());
        assertThat(view.termsHtml()).contains("<li>계약명: 미용실 예약 관리 앱</li>", "<li>기획·설계 — ₩600,000 (기한 2026-11-06)</li>");
        assertThat(view.paidDate()).isEqualTo(LocalDateTime.now(clock).minusDays(10).toLocalDate().toString().replace('-', '.'));
        assertThat(view.autoApproval().daysLeft()).isEqualTo(5);
        assertThat(view.milestones().get(1).canApprove()).isTrue();
        assertThat(contract.getClientSignature().getType()).isEqualTo(SignatureType.DRAWN);
        assertThat(contract.getClientSignature().getData()).startsWith("M");
        assertThat(contract.getSellerSignature().getType()).isEqualTo(SignatureType.TYPED);
        assertThat(contract.getSellerSignature().getData()).isEqualTo("이서연");
    }

    @Test
    void minjunHasUnreadNewsInTwoRoomsAndTheSellerHasNone() {
        ChatPage page = chats.page(minjun.getId(), null);

        assertThat(page.rooms()).extracting(ChatPage.RoomRow::counterpart).containsExactlyInAnyOrder("이서연", "정하은");
        assertThat(page.rooms()).extracting(ChatPage.RoomRow::unread).containsExactlyInAnyOrder(2L, 1L);
        assertThat(page.rooms()).extracting(ChatPage.RoomRow::badge)
                .containsExactlyInAnyOrder("미용실 예약 관리 앱 · 진행 중", "문의");
        assertThat(chats.page(seoyeon.getId(), null).unreadTotal()).isZero();
        assertThat(notifications.unreadCount(minjun.getId())).isEqualTo(2);
    }

    @Test
    void theBoardHasTwoOpenPublicRequestsAndTheDesignatedOneIsMatched() {
        tx.executeWithoutResult(status -> {
            assertThat(requests.countByTargetSellerIsNullAndStatus(RequestStatus.OPEN)).isEqualTo(2);
            assertThat(requests.findAll()).filteredOn(r -> !r.isPublicRequest()).extracting(r -> r.getStatus())
                    .containsExactly(RequestStatus.MATCHED);
        });
    }
}
