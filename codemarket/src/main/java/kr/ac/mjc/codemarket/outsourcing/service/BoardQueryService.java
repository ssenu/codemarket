package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import kr.ac.mjc.codemarket.ai.model.AiEstimate;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardPage;
import kr.ac.mjc.codemarket.outsourcing.dto.BoardQuery;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingLabels;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestDetail;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestDetail.ProposalRow;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.model.ProposalStatus;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository.RequestProposals;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 게시판(O02)과 요청 상세. 게시판에는 공개 요청만 보인다. 요청 상세는 공개 요청이면 누구나, 지정 요청이면 의뢰인과 그 제작자만 본다(아니면 404).
 * 제안 내용은 의뢰인과 그 제안을 한 판매자만 보고, 다른 사람에게는 수만 보인다(스펙 7.5). 붙인 AI 견적도 의뢰인에게만 보인다.
 */
@Service
public class BoardQueryService {

    private static final int EXCERPT = 120;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일", Locale.KOREAN);

    private final OutsourcingRequestRepository requests;
    private final ProposalRepository proposals;
    private final ChatRoomRepository rooms;
    private final SellerProfileRepository sellers;
    private final Clock clock;

    public BoardQueryService(OutsourcingRequestRepository requests, ProposalRepository proposals, ChatRoomRepository rooms,
            SellerProfileRepository sellers, Clock clock) {
        this.requests = requests;
        this.proposals = proposals;
        this.rooms = rooms;
        this.sellers = sellers;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public BoardPage board(BoardQuery query) {
        Page<OutsourcingRequest> page = requests.searchBoard(query.openOnly(), query.searchPlatforms(), query.budget().getMin(),
                query.budget().getMax(), PageRequest.of(query.page() - 1, BoardQuery.PAGE_SIZE, query.sort().getSort()));
        Map<Long, Long> counts = new HashMap<>();
        if (!page.isEmpty()) {
            for (RequestProposals row : proposals.countByRequestIds(page.map(OutsourcingRequest::getId).toList())) {
                counts.put(row.getRequestId(), row.getProposals().longValue());
            }
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<BoardPage.Row> rows = page.map(r -> row(r, counts.getOrDefault(r.getId(), 0L), now)).toList();
        int totalPages = page.getTotalPages();
        int first = Math.max(1, query.page() - 4);
        int last = Math.min(totalPages, first + 9);
        List<BoardPage.PageLink> links = totalPages <= 1 ? List.of()
                : IntStream.rangeClosed(first, last).mapToObj(n -> new BoardPage.PageLink(n, query.url(n), n == query.page())).toList();
        return new BoardPage(query, rows, page.getTotalElements(), requests.countByTargetSellerIsNullAndStatus(RequestStatus.OPEN),
                List.of(Platform.values()), List.of(BoardQuery.Budget.values()), List.of(BoardQuery.SortOption.values()), links,
                query.page() > 1 ? query.url(query.page() - 1) : null, query.page() < totalPages ? query.url(query.page() + 1) : null);
    }

    /** viewerId는 비회원이면 null이다. */
    @Transactional(readOnly = true)
    public RequestDetail detail(long requestId, Long viewerId) {
        OutsourcingRequest request = requests.findById(requestId).orElseThrow(BoardQueryService::notFound);
        boolean client = viewerId != null && request.getClient().getId().equals(viewerId);
        boolean target = viewerId != null && !request.isPublicRequest() && request.getTargetSeller().getId().equals(viewerId);
        if (!request.isPublicRequest() && !client && !target) {
            throw notFound();
        }
        List<Proposal> all = proposals.findByRequestIdOrderByIdDesc(requestId);
        Map<Long, Long> roomBySeller = new HashMap<>();
        for (ChatRoom room : rooms.findByRequestIdOrderByIdAsc(requestId)) {
            roomBySeller.putIfAbsent(room.getSeller().getId(), room.getId());
        }
        boolean closed = request.getStatus() == RequestStatus.CLOSED;
        List<ProposalRow> rows = client
                ? all.stream().map(p -> proposalRow(p, roomBySeller, !closed)).toList()
                : List.of();
        ProposalRow own = viewerId == null || client ? null
                : all.stream().filter(p -> p.getSeller().getId().equals(viewerId)).findFirst()
                        .map(p -> proposalRow(p, roomBySeller, false)).orElse(null);
        Long roomId = request.isPublicRequest() ? null
                : roomBySeller.get(request.getTargetSeller().getId());
        // AI 견적은 의뢰인의 비공개 자원이다: 범위와 다시 보기 링크는 의뢰인에게만 보인다.
        AiEstimate estimate = client ? request.getAiEstimate() : null;
        String aiRange = estimate == null ? null
                : OutsourcingLabels.won(estimate.getMinPrice()) + " ~ " + OutsourcingLabels.won(estimate.getMaxPrice());
        // 손님(비회원)으로 만든 견적은 그 세션에서만 열려, 세션이 끝나면 링크가 404가 된다: 회원 소유 견적에만 링크를 건다.
        String aiUrl = estimate == null || estimate.getUser() == null ? null : "/ai/estimate?result=" + estimate.getId();
        return new RequestDetail(request.getId(), request.getTitle(), request.getBody(), request.getPlatform().getLabel(),
                OutsourcingLabels.budget(request.getBudgetMin(), request.getBudgetMax()),
                request.getDueDate() == null ? null : request.getDueDate().format(DATE),
                OutsourcingLabels.requestStatus(request.getStatus()), OutsourcingLabels.requestBadge(request.getStatus()),
                request.getCreatedAt().format(DATE), request.isPublicRequest(), request.getClient().getNickname(),
                request.isPublicRequest() ? null : request.getTargetSeller().getNickname(), aiRange, aiUrl, all.size(), client,
                client && !closed, roomId, proposeState(request, viewerId, client, own != null), own, rows);
    }

    private String proposeState(OutsourcingRequest request, Long viewerId, boolean client, boolean proposed) {
        if (!request.isPublicRequest() || client || proposed) {
            return "NONE";
        }
        if (request.getStatus() != RequestStatus.OPEN) {
            return "CLOSED";
        }
        if (viewerId == null) {
            return "LOGIN";
        }
        SellerProfile profile = sellers.findByUserId(viewerId).orElse(null);
        if (profile == null) {
            return "NOT_SELLER";
        }
        return profile.isOutsourcingAvailable() ? "FORM" : "OUTSOURCING_OFF";
    }

    private static ProposalRow proposalRow(Proposal proposal, Map<Long, Long> roomBySeller, boolean selectable) {
        User seller = proposal.getSeller();
        boolean selected = proposal.getStatus() == ProposalStatus.SELECTED;
        return new ProposalRow(proposal.getId(), seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                seller.isActive(), proposal.getPrice(), proposal.getMessage(), proposal.getCreatedAt().format(DATE), selected,
                selectable && !selected && seller.isActive(), selected ? roomBySeller.get(seller.getId()) : null);
    }

    private BoardPage.Row row(OutsourcingRequest r, long proposalCount, LocalDateTime now) {
        String body = r.getBody().replaceAll("\\s+", " ").strip();
        String excerpt = body.codePointCount(0, body.length()) > EXCERPT
                ? body.substring(0, body.offsetByCodePoints(0, EXCERPT)) + "…" : body;
        boolean open = r.getStatus() == RequestStatus.OPEN;
        String due = null;
        boolean soon = false;
        if (r.getDueDate() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(clock), r.getDueDate());
            soon = open && days >= 0 && days <= 3;
            due = soon ? "D-" + days : r.getDueDate().format(DATE) + " 마감";
        }
        String label = soon ? "마감 임박" : OutsourcingLabels.requestStatus(r.getStatus());
        String badge = soon ? "badge-warning" : OutsourcingLabels.requestBadge(r.getStatus());
        return new BoardPage.Row(r.getId(), r.getTitle(), excerpt, r.getPlatform().getLabel(),
                OutsourcingLabels.budget(r.getBudgetMin(), r.getBudgetMax()), due, proposalCount, ago(r.getCreatedAt(), now), label, badge,
                r.getAiEstimate() != null, open);
    }

    private static String ago(LocalDateTime at, LocalDateTime now) {
        Duration duration = Duration.between(at, now);
        if (duration.toMinutes() < 1) {
            return "방금 전";
        }
        if (duration.toHours() < 1) {
            return duration.toMinutes() + "분 전";
        }
        if (duration.toDays() < 1) {
            return duration.toHours() + "시간 전";
        }
        return at.toLocalDate().equals(now.toLocalDate().minusDays(1)) ? "어제" : at.format(DAY);
    }

    private static BusinessException notFound() {
        return BusinessException.notFound("요청을 찾을 수 없습니다.");
    }
}
