package kr.ac.mjc.codemarket.issue.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.IssueCreated;
import kr.ac.mjc.codemarket.issue.model.Issue;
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

/** 이슈 쓰기(스펙 7.3). 볼 수 없는 상품과 이슈는 404, 볼 수는 있지만 할 수 없는 일은 403이다. */
@Service
public class IssueService {

    private final IssueRepository issues;
    private final ProductVersionRepository versions;
    private final UserRepository users;
    private final IssueAccess access;
    private final NotificationService notifications;

    public IssueService(IssueRepository issues, ProductVersionRepository versions, UserRepository users, IssueAccess access,
            NotificationService notifications) {
        this.issues = issues;
        this.versions = versions;
        this.users = users;
        this.access = access;
        this.notifications = notifications;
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

    static String link(Issue issue) {
        return "/products/" + issue.getProduct().getId() + "/issues/" + issue.getId();
    }

    /** 탈퇴한 회원에게는 알림을 남기지 않는다. */
    private void notifyIfActive(User user, NotificationType type, String message, String link) {
        if (user.isActive()) {
            notifications.notify(user.getId(), type, message, link);
        }
    }
}
