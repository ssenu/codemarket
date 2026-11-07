package kr.ac.mjc.codemarket.issue.model;

import static kr.ac.mjc.codemarket.support.Entities.NOW;
import static kr.ac.mjc.codemarket.support.Entities.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import org.junit.jupiter.api.Test;

class IssueTest {

    private static final long SELLER = 1;
    private static final long AUTHOR = 2;

    private final Product product = new Product(user(SELLER), ProductType.EXECUTABLE, ProductCategory.AUTOMATION, "t", "s", "d");
    private final ProductVersion version = new ProductVersion(product, "2.3.1", "변경", null);

    private Issue issue() {
        return new Issue(product, user(AUTHOR), IssueType.BUG, "제목", "본문", "Windows 11", null);
    }

    private Issue inProgress() {
        Issue issue = issue();
        issue.acknowledge();
        issue.startProgress();
        return issue;
    }

    private Issue resolved() {
        Issue issue = inProgress();
        issue.resolve(version, NOW);
        return issue;
    }

    @Test
    void movesThroughStatusesInOrder() {
        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        issue.acknowledge();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.ACKNOWLEDGED);
        issue.startProgress();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.IN_PROGRESS);
        issue.resolve(version, NOW);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getResolvedAt()).isEqualTo(NOW);
        assertThat(issue.getResolvedVersion()).isSameAs(version);
    }

    @Test
    void statusesCannotBeSkipped() {
        assertThatThrownBy(() -> issue().startProgress()).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> issue().resolve(version, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void resolveNeedsVersion() {
        assertThatThrownBy(() -> inProgress().resolve(null, NOW)).isInstanceOf(BusinessException.class);
    }

    @Test
    void rejectNeedsReasonAndOpenStatus() {
        assertThatThrownBy(() -> issue().reject(" ")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> resolved().reject("사유")).isInstanceOf(BusinessException.class);

        Issue issue = issue();
        issue.reject("재현되지 않습니다.");
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.REJECTED);
        assertThat(issue.getRejectReason()).isEqualTo("재현되지 않습니다.");
    }

    @Test
    void authorCanReopenOnce() {
        Issue issue = resolved();
        issue.reopen(AUTHOR);
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.getResolvedAt()).isNull();

        issue.acknowledge();
        issue.startProgress();
        issue.resolve(version, NOW);
        assertThatThrownBy(() -> issue.reopen(AUTHOR)).isInstanceOf(BusinessException.class);
    }

    @Test
    void onlyAuthorCanReopenAndOnlyClosedIssues() {
        assertThatThrownBy(() -> resolved().reopen(SELLER)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> issue().reopen(AUTHOR)).isInstanceOf(BusinessException.class);
    }

    @Test
    void firstSellerReplyTimeIsKept() {
        Issue issue = issue();
        issue.recordSellerReply(NOW);
        issue.recordSellerReply(NOW.plusDays(1));
        assertThat(issue.getFirstSellerReplyAt()).isEqualTo(NOW);
    }

    @Test
    void privateIssueIsVisibleToAuthorSellerAndAdminOnly() {
        Issue issue = issue();
        assertThat(issue.canView(99, false)).isTrue();

        issue.changePrivacy(true);
        assertThat(issue.canView(AUTHOR, false)).isTrue();
        assertThat(issue.canView(SELLER, false)).isTrue();
        assertThat(issue.canView(99, true)).isTrue();
        assertThat(issue.canView(99, false)).isFalse();
    }
}
