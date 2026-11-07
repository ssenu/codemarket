package kr.ac.mjc.codemarket.issue.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.dto.IssueDetail;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.Filter;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.PageLink;
import kr.ac.mjc.codemarket.issue.dto.IssueListPage.VersionOption;
import kr.ac.mjc.codemarket.issue.dto.IssueQuery;
import kr.ac.mjc.codemarket.issue.dto.MyIssueView;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository.IssueCommentCount;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.dto.ProductOptions;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * M03 이슈 목록과 상세. 열람 권한은 IssueAccess와 같다. 볼 수 없는 비공개 이슈는 목록과 개수에서 빠진다(판매자, 관리자, 쓴 사람만 본다).
 * 구매자의 닉네임은 첫 글자만 보이고 나머지는 가린다(시안). 판매자, 관리자, 탈퇴한 회원, 보는 사람 자신은 그대로 보인다.
 */
@Service
public class IssueQueryService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final IssueRepository issues;
    private final IssueCommentRepository comments;
    private final ProductVersionRepository versions;
    private final IssueAccess access;
    private final IssueStatsService stats;
    private final OrderQueryService orderQueries;
    private final MarkdownRenderer markdown;

    public IssueQueryService(IssueRepository issues, IssueCommentRepository comments, ProductVersionRepository versions, IssueAccess access,
            IssueStatsService stats, OrderQueryService orderQueries, MarkdownRenderer markdown) {
        this.issues = issues;
        this.comments = comments;
        this.versions = versions;
        this.access = access;
        this.stats = stats;
        this.orderQueries = orderQueries;
        this.markdown = markdown;
    }

    /** selectedIssueId는 오른쪽에 펼친 이슈다. 목록에서 그 줄을 강조한다. */
    @Transactional(readOnly = true)
    public IssueListPage list(IssueQuery query, Long viewerId, boolean admin, Long selectedIssueId) {
        Product product = access.viewableProduct(query.productId(), viewerId, admin);
        long productId = product.getId();
        List<IssueType> types = query.typesOrAll();
        boolean seller = viewerId != null && product.isOwnedBy(viewerId);
        boolean seeAll = seller || admin;
        long viewer = viewerId == null ? -1 : viewerId;
        Page<Issue> page = issues.findVisible(productId, query.statuses(), types, seeAll, viewer,
                PageRequest.of(query.page() - 1, IssueQuery.PAGE_SIZE, Sort.by(Sort.Direction.DESC, "id")));
        List<Issue> list = page.getContent();
        Set<Long> buyers = orderQueries.purchasedAmong(productId, list.stream().map(i -> i.getAuthor().getId()).collect(Collectors.toSet()));
        Map<Long, Long> commentCounts = list.isEmpty() ? Map.of()
                : comments.countCommentsByIssueIds(list.stream().map(Issue::getId).toList()).stream()
                        .collect(Collectors.toMap(IssueCommentCount::getIssueId, IssueCommentCount::getCount));
        List<IssueListPage.Row> rows = list.stream()
                .map(issue -> row(issue, query, viewerId, selectedIssueId, buyers, commentCounts.getOrDefault(issue.getId(), 0L)))
                .toList();

        long open = issues.countVisibleOfTypes(productId, IssueLabels.OPEN_STATUSES, types, seeAll, viewer);
        long closed = issues.countVisibleOfTypes(productId, IssueLabels.CLOSED_STATUSES, types, seeAll, viewer);
        List<Filter> states = List.of(
                new Filter("열림 " + open, query.urlForState("open"), "open".equals(query.state())),
                new Filter("닫힘 " + closed, query.urlForState("closed"), "closed".equals(query.state())),
                new Filter("전체 " + (open + closed), query.urlForState("all"), "all".equals(query.state())));
        List<Filter> typeFilters = new ArrayList<>();
        for (IssueType type : IssueType.values()) {
            typeFilters.add(new Filter(IssueLabels.typeIcon(type) + " " + IssueLabels.typeLabel(type), query.urlToggling(type),
                    query.types().contains(type)));
        }
        String empty = open + closed == 0 && query.types().isEmpty() ? "아직 올라온 이슈가 없습니다." : "조건에 맞는 이슈가 없습니다.";

        int totalPages = page.getTotalPages();
        String previous = query.page() > 1 && totalPages > 0 ? query.urlForPage(Math.min(query.page() - 1, totalPages)) : null;
        String next = query.page() < totalPages ? query.urlForPage(query.page() + 1) : null;
        List<ProductVersion> approved = versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId);
        return new IssueListPage(header(product, viewerId, admin, approved), query, rows, empty, states, typeFilters,
                pages(query, totalPages), previous, next, writeState(product, viewerId), versionOptions(approved));
    }

    /** 다른 상품의 이슈 번호를 주소에 넣으면 404다. */
    @Transactional(readOnly = true)
    public IssueDetail detail(long productId, long issueId, Long viewerId, boolean admin) {
        Issue issue = access.viewableIssue(issueId, viewerId, admin);
        Product product = issue.getProduct();
        if (product.getId() != productId) {
            throw BusinessException.notFound("이슈를 찾을 수 없습니다.");
        }
        List<IssueComment> entries = comments.findByIssueIdOrderByIdAsc(issueId);
        Set<Long> people = new HashSet<>();
        people.add(issue.getAuthor().getId());
        entries.forEach(c -> people.add(c.getAuthor().getId()));
        Set<Long> buyers = orderQueries.purchasedAmong(productId, people);

        boolean seller = viewerId != null && product.isOwnedBy(viewerId);
        boolean buyer = access.canWrite(product, viewerId);
        boolean canComment = viewerId != null && (seller || admin || buyer);
        boolean author = viewerId != null && viewerId.equals(issue.getAuthor().getId());
        boolean closed = IssueLabels.CLOSED_STATUSES.contains(issue.getStatus());

        IssueDetail.Entry opening = new IssueDetail.Entry("COMMENT", displayName(issue.getAuthor(), product, viewerId),
                SellerCard.initialOf(issue.getAuthor().getNickname()), false, issue.getAuthor().isAdmin(), true,
                buyers.contains(issue.getAuthor().getId()), issue.getCreatedAt().format(DATE), markdown.render(issue.getBody()), null);
        List<IssueDetail.Entry> timeline = entries.stream().map(c -> entry(c, issue, product, viewerId, buyers)).toList();
        List<VersionOption> resolveOptions = seller
                ? versionOptions(versions.findByProductIdAndApprovedAtIsNotNullOrderByIdDesc(productId))
                : List.of();
        return new IssueDetail(issue.getId(), issue.getTitle(), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.typeIcon(issue.getType()), issue.getStatus().name(), IssueLabels.statusLabel(issue.getStatus()),
                IssueLabels.statusBadge(issue.getStatus()), issue.isPrivateIssue(),
                issue.getAffectedVersion() == null ? null : issue.getAffectedVersion().getVersion(), issue.getEnvironment(),
                issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(), opening, timeline, canComment,
                seller, author && buyer && closed && !issue.isReopened(), resolveOptions);
    }

    /** 내 정보(U01)의 내 이슈. 비공개 이슈도 내 것이라 보인다. 환불한 뒤 상품이 내려가 볼 수 없게 된 이슈는 링크 없이 보인다. */
    @Transactional(readOnly = true)
    public List<MyIssueView> mine(long userId) {
        List<Issue> list = issues.findTop100ByAuthorIdOrderByIdDesc(userId);
        if (list.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> commentCounts = comments.countCommentsByIssueIds(list.stream().map(Issue::getId).toList()).stream()
                .collect(Collectors.toMap(IssueCommentCount::getIssueId, IssueCommentCount::getCount));
        return list.stream().map(issue -> {
            Product product = issue.getProduct();
            IssueStatus status = issue.getStatus();
            return new MyIssueView(issue.getId(), issue.getTitle(), "/products/" + product.getId() + "/issues/" + issue.getId(),
                    access.canViewProduct(product, userId, false), product.getTitle(), IssueLabels.typeLabel(issue.getType()),
                    IssueLabels.typeBadge(issue.getType()), IssueLabels.stateIcon(status), IssueLabels.stateClass(status),
                    IssueLabels.statusLabel(status), IssueLabels.statusBadge(status),
                    issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(), issue.isPrivateIssue(),
                    commentCounts.getOrDefault(issue.getId(), 0L), issue.getCreatedAt().format(DATE));
        }).toList();
    }

    private IssueListPage.Row row(Issue issue, IssueQuery query, Long viewerId, Long selectedIssueId, Set<Long> buyers,
            long commentCount) {
        IssueStatus status = issue.getStatus();
        return new IssueListPage.Row(issue.getId(), issue.isPrivateIssue(), issue.getTitle(), query.issueUrl(issue.getId()),
                issue.getId().equals(selectedIssueId), IssueLabels.typeLabel(issue.getType()), IssueLabels.typeBadge(issue.getType()),
                IssueLabels.stateIcon(status), IssueLabels.stateClass(status), IssueLabels.statusLabel(status), IssueLabels.statusBadge(status),
                displayName(issue.getAuthor(), issue.getProduct(), viewerId), buyers.contains(issue.getAuthor().getId()),
                issue.getCreatedAt().format(DATE), issue.getResolvedVersion() == null ? null : issue.getResolvedVersion().getVersion(),
                status == IssueStatus.REJECTED ? issue.getRejectReason() : null, commentCount);
    }

    private IssueDetail.Entry entry(IssueComment comment, Issue issue, Product product, Long viewerId, Set<Long> buyers) {
        User user = comment.getAuthor();
        boolean status = comment.getKind() == IssueCommentKind.STATUS_CHANGE;
        return new IssueDetail.Entry(comment.getKind().name(), displayName(user, product, viewerId), SellerCard.initialOf(user.getNickname()),
                product.isOwnedBy(user.getId()), user.isAdmin(), user.getId().equals(issue.getAuthor().getId()), buyers.contains(user.getId()),
                comment.getCreatedAt().format(DATE), status ? null : markdown.render(comment.getBody()), status ? comment.getBody() : null);
    }

    private IssueListPage.Header header(Product product, Long viewerId, boolean admin, List<ProductVersion> approved) {
        User seller = product.getSeller();
        boolean productVisible = product.getStatus() == ProductStatus.PUBLISHED || admin || (viewerId != null && product.isOwnedBy(viewerId));
        String thumbUrl = product.getScreenshotFileIds().isEmpty() ? null : "/files/" + product.getScreenshotFileIds().getFirst();
        return new IssueListPage.Header(product.getId(), product.getTitle(), ProductOptions.typeLabel(product.getType()),
                product.getType() == ProductType.EXECUTABLE, approved.isEmpty() ? null : approved.getFirst().getVersion(), thumbUrl,
                "th-" + (product.getId() % 6 + 1), ProductOptions.categoryIcon(product.getCategory()), productVisible, seller.getId(),
                seller.getNickname(), seller.isActive(), stats.forSeller(seller.getId()), approved.size(), product.getRatingCount(),
                stats.openCount(product.getId(), viewerId, viewerId != null && product.isOwnedBy(viewerId) || admin));
    }

    private String writeState(Product product, Long viewerId) {
        if (viewerId == null) {
            return "LOGIN";
        }
        if (product.isOwnedBy(viewerId)) {
            return "SELLER";
        }
        return access.canWrite(product, viewerId) ? "WRITE" : "BUYERS_ONLY";
    }

    private static List<VersionOption> versionOptions(List<ProductVersion> approved) {
        List<VersionOption> options = new ArrayList<>();
        for (int i = 0; i < approved.size(); i++) {
            ProductVersion version = approved.get(i);
            options.add(new VersionOption(version.getId(), "v" + version.getVersion() + (i == 0 ? " (최신)" : "")));
        }
        return options;
    }

    private static List<PageLink> pages(IssueQuery query, int totalPages) {
        List<PageLink> links = new ArrayList<>();
        int first = Math.max(1, Math.min(query.page() - 2, totalPages - 4));
        int last = Math.min(totalPages, first + 4);
        for (int number = first; number <= last; number++) {
            links.add(new PageLink(number, query.urlForPage(number), number == query.page()));
        }
        return links;
    }

    /** 구매자의 닉네임은 "윤**"처럼 가린다. 판매자, 관리자, 탈퇴한 회원("탈퇴한 회원"), 보는 사람 자신은 그대로 보인다. */
    static String displayName(User user, Product product, Long viewerId) {
        String nickname = user.getNickname();
        if (!user.isActive() || user.isAdmin() || product.isOwnedBy(user.getId()) || user.getId().equals(viewerId)) {
            return nickname;
        }
        return SellerCard.initialOf(nickname) + "**";
    }
}
