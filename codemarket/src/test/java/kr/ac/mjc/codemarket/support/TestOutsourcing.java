package kr.ac.mjc.codemarket.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.outsourcing.service.ChatRoomService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.outsourcing.service.QuoteItems;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.transaction.support.TransactionTemplate;

/** 외주 테스트의 준비 도우미. 채팅방과 계약을 만든다. */
public class TestOutsourcing {

    private final ChatRoomService chatRooms;
    private final OutsourcingRequestService requests;
    private final ChatRoomRepository rooms;
    private final QuoteRepository quotes;
    private final ContractRepository contracts;
    private final QuoteItems quoteItems;
    private final TransactionTemplate tx;
    private final Clock clock;

    public TestOutsourcing(ChatRoomService chatRooms, OutsourcingRequestService requests, ChatRoomRepository rooms, QuoteRepository quotes,
            ContractRepository contracts, QuoteItems quoteItems, TransactionTemplate tx, Clock clock) {
        this.chatRooms = chatRooms;
        this.requests = requests;
        this.rooms = rooms;
        this.quotes = quotes;
        this.contracts = contracts;
        this.quoteItems = quoteItems;
        this.tx = tx;
        this.clock = clock;
    }

    /** 요청 없는 문의 방("문의하기"). */
    public long inquiryRoom(User client, User seller) {
        return chatRooms.openInquiry(client.getId(), seller.getId(), null).roomId();
    }

    /** 지정 요청과 그 채팅방. 방 id를 돌려준다. */
    public long requestRoom(User client, User seller, String title) {
        return requests.create(client.getId(), new CreateRequest(title, title + " 요구사항", Platform.WEB, 1_000_000L, 2_000_000L, null,
                seller.getId(), null), List.of()).roomId();
    }

    /**
     * 두 단계(설계 600,000원, 개발 400,000원)짜리 견적을 수락하고 양측이 동의해 결제까지 끝낸 진행 중 계약. 서비스를 거치지 않고
     * 엔티티로 만든다(결제 기록과 알림은 없다). 계약 id를 돌려준다.
     */
    public long paidContract(long roomId) {
        return tx.execute(status -> {
            ChatRoom room = rooms.findById(roomId).orElseThrow();
            List<QuoteMilestone> items = List.of(new QuoteMilestone("설계", "화면 설계", 600_000, null),
                    new QuoteMilestone("개발", "기능 개발", 400_000, null));
            Quote quote = quotes.save(new Quote(room, room.getSeller(), 1_000_000, quoteItems.write(items), 1, "소스코드"));
            quote.accept();
            Contract contract = contracts.save(Contract.fromQuote(quote, room, "테스트 계약", "약관", items));
            LocalDateTime now = LocalDateTime.now(clock);
            contract.agree(room.getClient().getId(), now);
            contract.agree(room.getSeller().getId(), now);
            contract.markPaid(new BigDecimal("0.10"), now);
            return contract.getId();
        });
    }
}
