package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.ContractCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.DeliveryCard;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.FileView;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.QuoteCard;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import org.springframework.stereotype.Component;

/** 메시지 엔티티를 화면용 MessageView로 바꾼다. 읽기 트랜잭션 안에서 쓴다(지연 로딩). */
@Component
public class MessageViews {

    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일 (E)", Locale.KOREAN);
    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("a h:mm", Locale.KOREAN);
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final QuoteItems quoteItems;

    public MessageViews(QuoteItems quoteItems) {
        this.quoteItems = quoteItems;
    }

    public MessageView of(Message message, long viewerId) {
        boolean mine = message.getSender() != null && message.getSender().getId() == viewerId;
        String sender = message.getSender() == null ? null : message.getSender().getNickname();
        return new MessageView(message.getId(), message.getType().name(), mine, sender, message.getBody(), message.isMasked(),
                message.getCreatedAt().format(DATE), message.getCreatedAt().format(TIME),
                message.getFile() == null ? null : file(message.getFile()),
                message.getQuote() == null ? null : quote(message.getQuote(), viewerId),
                message.getContract() == null ? null : contract(message.getContract()),
                message.getDelivery() == null ? null : delivery(message.getDelivery()));
    }

    public static FileView file(StoredFile file) {
        return new FileView(file.getId(), file.getOriginalName(), size(file.getSizeBytes()), "/api/files/" + file.getId() + "/download");
    }

    /** 1.2MB, 340KB, 12B처럼 보인다. */
    static String size(long bytes) {
        if (bytes >= 1024L * 1024) {
            return "%.1fMB".formatted(bytes / (1024.0 * 1024));
        }
        return bytes >= 1024 ? "%dKB".formatted(Math.round(bytes / 1024.0)) : bytes + "B";
    }

    private QuoteCard quote(Quote quote, long viewerId) {
        boolean canRespond = quote.getStatus() == QuoteStatus.SENT && quote.getRoom().getClient().getId() == viewerId;
        return new QuoteCard(quote.getId(), quote.getStatus().name(), OutsourcingLabels.quoteStatus(quote.getStatus()),
                OutsourcingLabels.quoteBadge(quote.getStatus()), quote.getTotal(), quote.getRevisionLimit(), quote.getDeliverables(),
                quoteItems.read(quote.getMilestones()).stream()
                        .map(item -> new QuoteCard.Item(item.title(), item.description(), item.amount(),
                                item.dueDate() == null ? null : item.dueDate().toString()))
                        .toList(),
                canRespond);
    }

    private static ContractCard contract(Contract contract) {
        return new ContractCard(contract.getId(), contract.getTitle(), contract.getStatus().name(),
                OutsourcingLabels.contractStatus(contract.getStatus()), OutsourcingLabels.contractBadge(contract.getStatus()),
                "/contracts/" + contract.getId());
    }

    private static DeliveryCard delivery(Delivery delivery) {
        Milestone milestone = delivery.getMilestone();
        String link = delivery.getLink() != null && WEB_URL.matcher(delivery.getLink()).matches() ? delivery.getLink() : null;
        return new DeliveryCard(delivery.getId(), milestone.getSeq(), milestone.getTitle(), milestone.getAmount(), delivery.getNote(),
                link, delivery.getFile() == null ? null : file(delivery.getFile()), "/contracts/" + milestone.getContract().getId());
    }
}
