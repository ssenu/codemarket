package kr.ac.mjc.codemarket.issue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.issue.dto.IssueRequests.StatusRequest;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.model.IssueType;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.issue.service.IssueService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductVersion;
import kr.ac.mjc.codemarket.market.repository.ProductVersionRepository;
import kr.ac.mjc.codemarket.order.service.PurchaseService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

/** 판매자의 상태 변경과 비공개 전환, 작성자의 재오픈, 구매자·판매자·관리자의 댓글(스펙 7.3, 7.7). */
class IssueWorkflowTest extends IntegrationTestBase {

    @Autowired
    private IssueRepository issues;
    @Autowired
    private IssueService issueService;
    @Autowired
    private ProductVersionRepository versions;
    @Autowired
    private PurchaseService purchases;
    @Autowired
    private JdbcTemplate jdbc;

    private User seller;
    private User author;
    private User admin;
    private Product product;
    private ProductVersion v1;
    private long issueId;

    @BeforeEach
    void setUp() {
        seller = testUsers.createSeller("seller@example.com", "박지훈");
        admin = testUsers.createAdmin("admin@example.com", "운영자");
        product = testProducts.published(seller, "ExcelBot Pro", 29_000);
        v1 = versions.findByProductIdOrderByIdDesc(product.getId()).getFirst();
        author = testIssues.buyer(product, "author@example.com", "윤서준");
        issueId = testIssues.open(product, author, IssueType.BUG, "정렬하면 멈춥니다");
    }

    private ResultActions changeStatus(User as, String status, Long versionId, String reason) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("status", status);
        body.put("resolvedVersionId", versionId);
        body.put("reason", reason);
        return mvc.perform(patch("/api/issues/" + issueId + "/status").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions comment(User as, String body) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/comments").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", body))));
    }

    private ResultActions reopen(User as) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/reopen").with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions privacy(User as, boolean value) throws Exception {
        return mvc.perform(post("/api/issues/" + issueId + "/private").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("privateIssue", value))));
    }

    private Issue issue() {
        return issues.findById(issueId).orElseThrow();
    }

    /** "종류|본문" 줄. 작성 순서대로. */
    private List<String> history() {
        return jdbc.queryForList("select concat(kind, '|', body) from issue_comment where issue_id = ? order by id", String.class, issueId);
    }

    /** 이슈 알림의 "받는 사람 id 종류" 줄. 새 이슈 알림과 주문 알림은 뺀다. */
    private List<String> notifications() {
        return jdbc.queryForList("""
                select concat(user_id, ' ', type) from notification
                where type in ('ISSUE_STATUS_CHANGED', 'ISSUE_COMMENTED') order by id
                """, String.class);
    }

    private void moveToInProgress() throws Exception {
        changeStatus(seller, "ACKNOWLEDGED", null, null).andExpect(status().isOk());
        changeStatus(seller, "IN_PROGRESS", null, null).andExpect(status().isOk());
    }

    @Test
    void sellerMovesIssueThroughStatusesAndEveryStepIsRecorded() throws Exception {
        moveToInProgress();
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isOk()).andExpect(jsonPath("$.success").value(true));

        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue.getResolvedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(jdbc.queryForObject("select resolved_version_id from issue where id = ?", Long.class, issueId)).isEqualTo(v1.getId());
        assertThat(history()).containsExactly(
                "STATUS_CHANGE|상태를 확인됨으로 바꿨습니다.",
                "STATUS_CHANGE|상태를 진행 중으로 바꿨습니다.",
                "STATUS_CHANGE|v1.0.0에서 해결됨으로 표시했습니다.");
        assertThat(notifications()).containsExactly(
                author.getId() + " ISSUE_STATUS_CHANGED", author.getId() + " ISSUE_STATUS_CHANGED", author.getId() + " ISSUE_STATUS_CHANGED");
        assertThat(jdbc.queryForObject("select message from notification where type = 'ISSUE_STATUS_CHANGED' order by id desc limit 1",
                String.class)).isEqualTo("'ExcelBot Pro' 이슈(#" + issueId + ")가 해결됨 상태가 되었습니다.");
        assertThat(issue.getFirstSellerReplyAt()).as("상태 변경은 답변으로 세지 않는다").isNull();
    }

    @Test
    void statusesCannotBeSkippedAndResolveNeedsAnApprovedVersion() throws Exception {
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이슈 상태를 이 순서로 바꿀 수 없습니다."));
        changeStatus(seller, "IN_PROGRESS", null, null).andExpect(status().isConflict());
        changeStatus(seller, "OPEN", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("다시 열기는 작성자만 할 수 있습니다."));

        moveToInProgress();
        changeStatus(seller, "RESOLVED", null, null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("해결된 버전을 선택해 주세요."));
        ProductVersion other = versions.findByProductIdOrderByIdDesc(testProducts.published(seller, "다른 상품", 10_000).getId()).getFirst();
        changeStatus(seller, "RESOLVED", other.getId(), null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("해결 버전은 이 상품의 승인된 버전에서 골라 주세요."));
        ProductVersion pending = testProducts.pendingVersion(product, "2.0.0");
        changeStatus(seller, "RESOLVED", pending.getId(), null).andExpect(status().isBadRequest());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.IN_PROGRESS);
        assertThat(history()).hasSize(2);
    }

    @Test
    void rejectNeedsReasonAndKeepsItInTheHistory() throws Exception {
        changeStatus(seller, "REJECTED", null, "   ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("반려 사유를 입력해 주세요."));
        changeStatus(seller, "REJECTED", null, "가".repeat(501)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("반려 사유는 500자까지 쓸 수 있습니다."));

        changeStatus(seller, "REJECTED", null, "  Excel COM 의존이라 지원할 수 없습니다.  ").andExpect(status().isOk());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.REJECTED);
        assertThat(issue().getRejectReason()).isEqualTo("Excel COM 의존이라 지원할 수 없습니다.");
        assertThat(history()).containsExactly("STATUS_CHANGE|반려했습니다. 사유: Excel COM 의존이라 지원할 수 없습니다.");
        changeStatus(seller, "REJECTED", null, "다시").andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 닫힌 이슈입니다."));
    }

    @Test
    void onlyTheSellerChangesStatusAndPrivacy() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        for (User user : List.of(author, otherBuyer, admin, testUsers.create("stranger@example.com", "구경꾼"))) {
            changeStatus(user, "ACKNOWLEDGED", null, null).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("판매자만 이슈 상태를 바꿀 수 있습니다."));
            privacy(user, true).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value("판매자만 공개 여부를 바꿀 수 있습니다."));
        }
        mvc.perform(patch("/api/issues/" + issueId + "/status").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("status", "ACKNOWLEDGED")))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/issues/999999/reopen").with(user(testUsers.principal(author))).with(csrf())).andExpect(status().isNotFound());

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue().isPrivateIssue()).isFalse();
    }

    @Test
    void authorReopensOnceAndTheSellerIsTold() throws Exception {
        reopen(author).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("닫힌 이슈만 다시 열 수 있습니다."));
        moveToInProgress();
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isOk());

        reopen(seller).andExpect(status().isForbidden()).andExpect(jsonPath("$.message").value("작성자만 다시 열 수 있습니다."));
        reopen(author).andExpect(status().isOk());

        Issue issue = issue();
        assertThat(issue.getStatus()).isEqualTo(IssueStatus.OPEN);
        assertThat(issue.isReopened()).isTrue();
        assertThat(issue.getResolvedAt()).isNull();
        assertThat(jdbc.queryForObject("select resolved_version_id from issue where id = ?", Long.class, issueId)).isNull();
        assertThat(history()).last().isEqualTo("STATUS_CHANGE|이슈를 다시 열었습니다.");
        assertThat(notifications()).last().isEqualTo(seller.getId() + " ISSUE_STATUS_CHANGED");

        changeStatus(seller, "REJECTED", null, "재현되지 않습니다.").andExpect(status().isOk());
        reopen(author).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("이슈는 한 번만 다시 열 수 있습니다."));
    }

    @Test
    void refundedAuthorCannotReopenButCommentOnAClosedIssueIsAccepted() throws Exception {
        User refunded = testUsers.create("refunded@example.com", "환불회원");
        long orderId = testIssues.pay(product, refunded);
        issueId = testIssues.open(product, refunded, IssueType.BUG, "환불 전에 남긴 이슈");
        moveToInProgress();
        changeStatus(seller, "RESOLVED", v1.getId(), null).andExpect(status().isOk());
        comment(refunded, "해결 뒤에 남기는 댓글").andExpect(status().isOk());
        purchases.refund(orderId, refunded.getId());
        long notificationsBefore = notifications().size();

        reopen(refunded).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 상품을 구매한 회원만 다시 열 수 있습니다."));

        assertThat(issue().getStatus()).isEqualTo(IssueStatus.RESOLVED);
        assertThat(issue().isReopened()).isFalse();
        assertThat(notifications()).hasSize((int) notificationsBefore);
    }

    @Test
    void buyersSellerAndAdminCommentAndTheSellersFirstReplyIsKept() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        comment(author, "추가 정보: 병합 셀이 있으면 멈춥니다.").andExpect(status().isOk()).andExpect(jsonPath("$.data.id").isNumber());
        comment(otherBuyer, "저도 같은 문제를 겪었어요.").andExpect(status().isOk());
        LocalDateTime firstReply = LocalDateTime.now(clock).plusHours(5);
        clock.advance(Duration.ofHours(5));
        comment(seller, "재현했습니다. 이번 주에 고치겠습니다.").andExpect(status().isOk());
        clock.advance(Duration.ofHours(1));
        comment(seller, "수정 중입니다.").andExpect(status().isOk());
        comment(admin, "운영자가 확인했습니다.").andExpect(status().isOk());

        assertThat(issue().getFirstSellerReplyAt()).isEqualTo(firstReply);
        assertThat(history()).containsExactly(
                "COMMENT|추가 정보: 병합 셀이 있으면 멈춥니다.", "COMMENT|저도 같은 문제를 겪었어요.",
                "COMMENT|재현했습니다. 이번 주에 고치겠습니다.", "COMMENT|수정 중입니다.", "COMMENT|운영자가 확인했습니다.");
        long a = author.getId();
        long s = seller.getId();
        assertThat(notifications()).containsExactly(
                s + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED", s + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED",
                a + " ISSUE_COMMENTED", s + " ISSUE_COMMENTED");
    }

    @Test
    void peopleWithoutAPurchaseCannotCommentAndBlankOrLongCommentsAreRefused() throws Exception {
        comment(testUsers.create("stranger@example.com", "구경꾼"), "지나가다 남깁니다.").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("이 상품을 구매한 회원과 판매자만 댓글을 쓸 수 있습니다."));
        User refunded = testUsers.create("refunded@example.com", "환불회원");
        purchases.refund(testIssues.pay(product, refunded), refunded.getId());
        comment(refunded, "환불했지만 남깁니다.").andExpect(status().isForbidden());
        comment(author, "   ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("댓글을 입력해 주세요."));
        comment(author, "가".repeat(5001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("댓글은 5,000자까지 쓸 수 있습니다."));
        mvc.perform(post("/api/issues/" + issueId + "/comments").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("body", "익명")))).andExpect(status().isUnauthorized());

        assertThat(history()).isEmpty();
    }

    @Test
    void privateIssueLooksMissingToEveryoneButAuthorSellerAndAdmin() throws Exception {
        User otherBuyer = testIssues.buyer(product, "other@example.com", "서지우");
        privacy(seller, true).andExpect(status().isOk());
        assertThat(issue().isPrivateIssue()).isTrue();

        comment(otherBuyer, "볼 수 있나요?").andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("이슈를 찾을 수 없습니다."));
        comment(testUsers.create("stranger@example.com", "구경꾼"), "?").andExpect(status().isNotFound());
        changeStatus(otherBuyer, "ACKNOWLEDGED", null, null).andExpect(status().isNotFound());
        comment(author, "작성자는 씁니다.").andExpect(status().isOk());
        comment(admin, "관리자도 씁니다.").andExpect(status().isOk());

        privacy(seller, false).andExpect(status().isOk());
        comment(otherBuyer, "이제 보입니다.").andExpect(status().isOk());
    }

    @Test
    void commentAndStatusChangeAtTheSameMomentDoNotOverwriteEachOther() throws Exception {
        for (int round = 0; round < 5; round++) {
            long id = testIssues.open(product, author, IssueType.QUESTION, "동시 처리 " + round);
            List<Callable<Boolean>> requests = List.of(
                    () -> {
                        issueService.changeStatus(id, seller.getId(), false, new StatusRequest(IssueStatus.ACKNOWLEDGED, null, null));
                        return true;
                    },
                    () -> {
                        issueService.comment(id, seller.getId(), false, "확인하고 있습니다.");
                        return true;
                    });
            assertThat(Races.run(requests)).containsExactly(true, true);

            Issue issue = issues.findById(id).orElseThrow();
            assertThat(issue.getStatus()).isEqualTo(IssueStatus.ACKNOWLEDGED);
            assertThat(issue.getFirstSellerReplyAt()).isNotNull();
        }
    }
}
