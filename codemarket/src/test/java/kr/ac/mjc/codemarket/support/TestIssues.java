package kr.ac.mjc.codemarket.support;

import kr.ac.mjc.codemarket.issue.dto.IssueRequests.CreateIssueRequest;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.order.service.OrderService;
import kr.ac.mjc.codemarket.user.model.User;

/** 이슈 테스트의 준비: 결제를 마친 구매자와, 그 구매자가 API와 같은 경로(IssueService.create)로 남긴 이슈. */
public class TestIssues {

    private final TestUsers testUsers;
    private final TestProducts testProducts;
    private final OrderService orders;
    private final IssueService issues;

    public TestIssues(TestUsers testUsers, TestProducts testProducts, OrderService orders, IssueService issues) {
        this.testUsers = testUsers;
        this.testProducts = testProducts;
        this.orders = orders;
        this.issues = issues;
    }

    /** 상품의 첫 등급을 결제까지 마친 회원을 만든다. */
    public User buyer(Product product, String email, String nickname) {
        User buyer = testUsers.create(email, nickname);
        pay(product, buyer);
        return buyer;
    }

    /** 이미 있는 회원이 상품의 첫 등급을 결제한다. 주문 id를 돌려준다. */
    public long pay(Product product, User buyer) {
        long orderId = orders.create(buyer.getId(), testProducts.firstTier(product).getId());
        orders.pay(orderId, buyer.getId(), true);
        return orderId;
    }

    /** 구매자가 발생 버전 없이 이슈를 남긴다. 이슈 id를 돌려준다. */
    public long open(Product product, User author, IssueType type, String title) {
        return issues.create(product.getId(), author.getId(), false,
                new CreateIssueRequest(type, title, title + " 본문", null, null)).id();
    }
}
