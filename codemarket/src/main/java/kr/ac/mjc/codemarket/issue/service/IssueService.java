package kr.ac.mjc.codemarket.issue.service;

import java.time.Clock;
import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.dto.IssueLabels;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CommentCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이슈 쓰기(스펙 7.3). 볼 수 없는 상품과 이슈는 404, 볼 수는 있지만 할 수 없는 일은 403, 순서가 맞지 않으면 409다.
 * 이미 있는 이슈를 바꾸는 요청은 이슈 행을 잠근 뒤 처리해 서로 덮어쓰지 않는다. 상태가 바뀌면 STATUS_CHANGE 기록을 남긴다.
 */
@Service
public class IssueService {

    private final IssueRepository issues;
    private final IssueCommentRepository comments;
    private final ProductVersionRepository versions;
    private final UserRepository users;
    private final IssueAccess access;
    private final NotificationService notifications;
    private final Clock clock;

    public IssueService(IssueRepository issues, IssueCommentRepository comments, ProductVersionRepository versions, UserRepository users,
            IssueAccess access, NotificationService notifications, Clock clock) {
        this.issues = issues;
        this.comments = comments;
        this.versions = versions;
        this.users = users;
        this.access = access;
        this.notifications = notifications;
        this.clock = clock;
    }

    /** 결제했고 환불하지 않은 구매자만 쓴다. 발생 버전은 구매자에게 열린(승인된) 이 상품의 버전만 고를 수 있다. */
    @Transactional
    public IssueCreated create(long productId, long userId, boolean admin, CreateIssueRequest request) {
        Product product = access.viewableProduct(productId, userId, admin);
        if (!access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원만 이슈를 남길 수 있습니다.");
        }
        ProductVersion affected = null;
        if (request.affectedVersionId() != null) {
            affected = versions.findById(request.affectedVersionId())
                    .filter(v -> v.getProduct().getId() == productId && v.isApproved())
                    .orElseThrow(() -> BusinessException.badRequest("발생 버전을 다시 골라 주세요."));
        }
        Issue issue = issues.save(new Issue(product, users.getReferenceById(userId), request.type(), request.title(), request.body(),
                request.environment(), affected));
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_OPENED,
                "'%s'에 새 이슈(#%d)가 올라왔습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
        return new IssueCreated(issue.getId());
    }

    /**
     * 구매자(작성자가 아니어도 된다), 판매자, 관리자가 쓴다. 판매자의 첫 댓글 시각은 이슈 응답률에 쓰인다(상태 변경은 답변으로 세지 않는다).
     * 작성자와 판매자 가운데 댓글을 쓴 사람이 아닌 쪽에 알린다.
     */
    @Transactional
    public CommentCreated comment(long issueId, long userId, boolean admin, String body) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        boolean seller = product.isOwnedBy(userId);
        if (!seller && !admin && !access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다.");
        }
        IssueComment comment = comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.COMMENT, body));
        if (seller) {
            issue.recordSellerReply(LocalDateTime.now(clock));
        }
        String message = "'%s' 이슈(#%d)에 새 댓글이 달렸습니다.".formatted(product.getTitle(), issue.getId());
        if (issue.getAuthor().getId() != userId) {
            notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_COMMENTED, message, link(issue));
        }
        if (!seller) {
            notifyIfActive(product.getSeller(), NotificationType.ISSUE_COMMENTED, message, link(issue));
        }
        return new CommentCreated(comment.getId());
    }

    /** 판매자만 바꾼다. 열림 → 확인됨 → 진행 중 → 해결됨 순서이고, 닫히기 전이면 언제든 사유와 함께 반려할 수 있다. */
    @Transactional
    public void changeStatus(long issueId, long userId, boolean admin, StatusRequest request) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        requireSeller(product, userId, "판매자만 이슈 상태를 바꿀 수 있습니다.");
        String record = switch (request.status()) {
            case ACKNOWLEDGED -> {
                issue.acknowledge();
                yield "상태를 확인됨으로 바꿨습니다.";
            }
            case IN_PROGRESS -> {
                issue.startProgress();
                yield "상태를 진행 중으로 바꿨습니다.";
            }
            case RESOLVED -> {
                ProductVersion version = request.resolvedVersionId() == null ? null : approvedVersion(product, request.resolvedVersionId());
                issue.resolve(version, LocalDateTime.now(clock));
                yield "v" + version.getVersion() + "에서 해결됨으로 표시했습니다.";
            }
            case REJECTED -> {
                issue.reject(request.reason());
                yield "반려했습니다. 사유: " + request.reason();
            }
            case OPEN -> throw BusinessException.badRequest("다시 열기는 작성자만 할 수 있습니다.");
        };
        comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.STATUS_CHANGE, record));
        notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_STATUS_CHANGED,
                "'%s' 이슈(#%d)가 %s 상태가 되었습니다.".formatted(product.getTitle(), issue.getId(), IssueLabels.statusLabel(issue.getStatus())),
                link(issue));
    }

    /** 해결됐거나 반려된 이슈를 작성자가 한 번 다시 연다. */
    @Transactional
    public void reopen(long issueId, long userId, boolean admin) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        issue.reopen(userId); // 작성자, 닫힘, 한 번 규칙은 엔티티가 확인한다. 아래에서 던지면 트랜잭션이 되돌린다.
        if (!access.canWrite(product, userId)) {
            throw BusinessException.forbidden("이 상품을 구매한 회원만 다시 열 수 있습니다.");
        }
        comments.save(new IssueComment(issue, users.getReferenceById(userId), IssueCommentKind.STATUS_CHANGE, "이슈를 다시 열었습니다."));
        notifyIfActive(product.getSeller(), NotificationType.ISSUE_STATUS_CHANGED,
                "'%s' 이슈(#%d)가 다시 열렸습니다.".formatted(product.getTitle(), issue.getId()), link(issue));
    }

    /**
     * 보안 문제처럼 공개하면 안 되는 이슈를 판매자가 비공개로 돌린다. 비공개 이슈는 작성자, 판매자, 관리자만 본다.
     * 공개 여부가 실제로 바뀌면 작성자에게 알린다(내 글이 누구에게 보이는지가 바뀌므로).
     */
    @Transactional
    public void changePrivacy(long issueId, long userId, boolean admin, boolean privateIssue) {
        Issue issue = access.lockedIssue(issueId, userId, admin);
        Product product = issue.getProduct();
        requireSeller(product, userId, "판매자만 공개 여부를 바꿀 수 있습니다.");
        if (issue.isPrivateIssue() == privateIssue) {
            return;
        }
        issue.changePrivacy(privateIssue);
        String message = privateIssue
                ? "판매자가 '%s' 이슈(#%d)를 비공개로 바꿨습니다. 작성자, 판매자, 관리자만 볼 수 있습니다."
                : "판매자가 '%s' 이슈(#%d)를 다시 공개했습니다.";
        notifyIfActive(issue.getAuthor(), NotificationType.ISSUE_STATUS_CHANGED, message.formatted(product.getTitle(), issue.getId()),
                link(issue));
    }

    static String link(Issue issue) {
        return "/products/" + issue.getProduct().getId() + "/issues/" + issue.getId();
    }

    /** 해결 버전도 구매자가 받을 수 있는(승인된) 버전이어야 한다. 심사 중인 새 버전은 승인된 뒤에 고른다. */
    private ProductVersion approvedVersion(Product product, long versionId) {
        return versions.findById(versionId)
                .filter(v -> v.getProduct().getId().equals(product.getId()) && v.isApproved())
                .orElseThrow(() -> BusinessException.badRequest("해결 버전은 이 상품의 승인된 버전에서 골라 주세요."));
    }

    private static void requireSeller(Product product, long userId, String message) {
        if (!product.isOwnedBy(userId)) {
            throw BusinessException.forbidden(message);
        }
    }

    /** 탈퇴한 회원에게는 알림을 남기지 않는다. */
    private void notifyIfActive(User user, NotificationType type, String message, String link) {
        if (user.isActive()) {
            notifications.notify(user.getId(), type, message, link);
        }
    }
}
