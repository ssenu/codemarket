package kr.ac.mjc.codemarket.issue.service;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.service.OrderQueryService;
import org.springframework.stereotype.Component;

/**
 * 이슈 화면과 API가 같이 쓰는 열람 권한. 볼 수 없는 상품과 비공개 이슈는 있는지조차 알리지 않는다(404).
 * 공개 상품의 이슈는 누구나 본다. 숨김·재심사 중인 상품은 판매자, 관리자, 산 사람(결제·구매 확정)만 본다.
 * 구매자는 상품이 내려가도 다운로드를 유지하므로(스펙 7.1) 이슈도 계속 보고 쓴다.
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class IssueAccess {

    private final ProductRepository products;
    private final IssueRepository issues;
    private final OrderQueryService orderQueries;

    public IssueAccess(ProductRepository products, IssueRepository issues, OrderQueryService orderQueries) {
        this.products = products;
        this.issues = issues;
        this.orderQueries = orderQueries;
    }

    public Product viewableProduct(long productId, Long viewerId, boolean admin) {
        Product product = products.findById(productId).orElseThrow(IssueAccess::productNotFound);
        if (!canViewProduct(product, viewerId, admin)) {
            throw productNotFound();
        }
        return product;
    }

    public boolean canViewProduct(Product product, Long viewerId, boolean admin) {
        if (product.getStatus() == ProductStatus.PUBLISHED || admin) {
            return true;
        }
        return viewerId != null && (product.isOwnedBy(viewerId) || orderQueries.hasPurchased(viewerId, product.getId()));
    }

    public boolean canViewIssue(Issue issue, Long viewerId, boolean admin) {
        return viewerId == null ? !issue.isPrivateIssue() : issue.canView(viewerId, admin);
    }

    /** 이슈와 그 상품을 모두 볼 수 있을 때만 돌려준다. */
    public Issue viewableIssue(long issueId, Long viewerId, boolean admin) {
        return check(issues.findById(issueId).orElseThrow(IssueAccess::issueNotFound), viewerId, admin);
    }

    /** viewableIssue와 같지만 행을 잠근다. 같은 이슈의 댓글, 상태 변경, 재오픈이 서로 덮어쓰지 않게 바꾸는 쪽에서 쓴다. */
    public Issue lockedIssue(long issueId, Long viewerId, boolean admin) {
        return check(issues.findWithLockById(issueId).orElseThrow(IssueAccess::issueNotFound), viewerId, admin);
    }

    /** 이슈를 남길 수 있는 사람: 결제했고 환불하지 않은 구매자. 판매자는 자기 상품을 살 수 없으므로 여기에 들지 않는다. */
    public boolean canWrite(Product product, Long viewerId) {
        return viewerId != null && orderQueries.hasPurchased(viewerId, product.getId());
    }

    private Issue check(Issue issue, Long viewerId, boolean admin) {
        if (!canViewProduct(issue.getProduct(), viewerId, admin) || !canViewIssue(issue, viewerId, admin)) {
            throw issueNotFound();
        }
        return issue;
    }

    private static BusinessException productNotFound() {
        return BusinessException.notFound("상품을 찾을 수 없습니다.");
    }

    private static BusinessException issueNotFound() {
        return BusinessException.notFound("이슈를 찾을 수 없습니다.");
    }
}
