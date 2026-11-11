package kr.ac.mjc.codemarket.common.dev;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.EstimateView;
import kr.ac.mjc.codemarket.ai.repository.AiEstimateRepository;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.issue.model.Issue;
import kr.ac.mjc.codemarket.issue.model.IssueComment;
import kr.ac.mjc.codemarket.issue.model.IssueCommentKind;
import kr.ac.mjc.codemarket.issue.model.IssueStatus;
import kr.ac.mjc.codemarket.issue.repository.IssueCommentRepository;
import kr.ac.mjc.codemarket.issue.repository.IssueRepository;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.LicenseRepository;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.support.DatabaseCleaner;
import kr.ac.mjc.codemarket.support.TestSupportConfig;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles({"test", "dev"})
@Import(TestSupportConfig.class)
class DevDataLoaderTest {

    @Autowired
    private DevDataLoader loader;
    @Autowired
    private DatabaseCleaner cleaner;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private PasswordEncoder encoder;
    @Autowired
    private UserRepository users;
    @Autowired
    private ProductRepository products;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private LicenseRepository licenses;
    @Autowired
    private IssueRepository issues;
    @Autowired
    private IssueCommentRepository issueComments;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private AiEstimateRepository estimates;
    @Autowired
    private AiEstimateQueryService estimateQueries;

    @BeforeEach
    void loadFresh() throws Exception {
        cleaner.clean();
        loader.run(null);
    }

    @Test
    void sampleAccountsCanLogIn() {
        for (String email : List.of("minjun@example.com", "jihun@example.com", "seoyeon@example.com", "haeun@example.com", "admin@example.com")) {
            User user = users.findByEmail(email).orElseThrow();
            assertThat(encoder.matches(DevDataLoader.SAMPLE_PASSWORD, user.getPasswordHash())).isTrue();
        }
        assertThat(users.findByEmail("admin@example.com").orElseThrow().isAdmin()).isTrue();
    }

    @Test
    void marketHasPublishedProductsAndOneInReview() {
        List<Product> all = products.findAll();
        assertThat(all).extracting(Product::getTitle).contains("ExcelBot Pro");
        assertThat(all).filteredOn(p -> p.getStatus() == ProductStatus.PUBLISHED).hasSize(3);
        assertThat(all).filteredOn(p -> p.getStatus() == ProductStatus.IN_REVIEW).hasSize(1);
        assertThat(all).filteredOn(p -> p.getTitle().equals("ExcelBot Pro")).first()
                .satisfies(p -> assertThat(p.getMinPrice()).isEqualTo(29_000));
    }

    @Test
    void buyerHasPurchasesWithLicenses() {
        assertThat(orders.findAll()).extracting(o -> o.getStatus()).containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.CONFIRMED);
        assertThat(licenses.count()).isEqualTo(2);
    }

    @Test
    void sampleContractMatchesDesign() {
        tx.executeWithoutResult(status -> {
            Contract contract = contracts.findAll().getFirst();
            assertThat(contract.getTitle()).isEqualTo("미용실 예약 관리 앱");
            assertThat(contract.getStatus()).isEqualTo(ContractStatus.IN_PROGRESS);
            assertThat(contract.getTotal()).isEqualTo(3_800_000);
            assertThat(contract.paidOutAmount()).isEqualTo(600_000);
            assertThat(contract.heldAmount()).isEqualTo(3_200_000);
            assertThat(contract.getMilestones()).extracting(Milestone::getStatus).containsExactly(
                    MilestoneStatus.APPROVED, MilestoneStatus.DELIVERED, MilestoneStatus.PENDING, MilestoneStatus.PENDING);
        });
    }

    @Test
    void sampleIssuesCoverEveryStateWithHistory() {
        tx.executeWithoutResult(status -> {
            List<Issue> all = issues.findAll(Sort.by("id"));
            assertThat(all).extracting(Issue::getStatus)
                    .containsExactly(IssueStatus.IN_PROGRESS, IssueStatus.OPEN, IssueStatus.RESOLVED, IssueStatus.OPEN);
            assertThat(all.get(0).getFirstSellerReplyAt()).isNotNull();
            assertThat(issueComments.findByIssueIdOrderByIdAsc(all.get(0).getId())).extracting(IssueComment::getKind)
                    .containsExactly(IssueCommentKind.STATUS_CHANGE, IssueCommentKind.COMMENT, IssueCommentKind.STATUS_CHANGE);
            assertThat(issueComments.findByIssueIdOrderByIdAsc(all.get(2).getId())).extracting(IssueComment::getKind, IssueComment::getBody)
                    .containsExactly(
                            org.assertj.core.api.Assertions.tuple(IssueCommentKind.STATUS_CHANGE, "상태를 확인됨으로 바꿨습니다."),
                            org.assertj.core.api.Assertions.tuple(IssueCommentKind.STATUS_CHANGE, "상태를 진행 중으로 바꿨습니다."),
                            org.assertj.core.api.Assertions.tuple(IssueCommentKind.COMMENT, "UTF-8 BOM을 넣도록 고쳤습니다. 내 정보에서 v2.3.1을 받아 주세요."),
                            org.assertj.core.api.Assertions.tuple(IssueCommentKind.STATUS_CHANGE, "v2.3.1에서 해결됨으로 표시했습니다."));
            assertThat(all.get(2).getAffectedVersion().getVersion()).isEqualTo("2.3.0");
            assertThat(all.get(2).getResolvedVersion().getVersion()).isEqualTo("2.3.1");
            assertThat(all.get(3).isPrivateIssue()).isTrue();
        });
    }

    @Test
    void otherSamplesExist() {
        assertThat(issues.count()).isEqualTo(4);
        assertThat(proposals.count()).isEqualTo(1);
        assertThat(estimates.count()).isEqualTo(1);
    }

    @Test
    void minjunsSavedEstimateReopensWithTheSampleFeaturesAndRecommendations() {
        User minjun = users.findByEmail("minjun@example.com").orElseThrow();

        EstimateView view = estimateQueries.forOwner(estimates.findAll().getFirst().getId(), minjun.getId());

        EstimateView.LevelRow beginner = view.levels().getFirst();
        assertThat(beginner.minPrice()).isEqualTo(240_000);
        assertThat(beginner.maxPrice()).isEqualTo(380_000);
        assertThat(view.totalHours()).isEqualTo(26);
        assertThat(view.durationText()).isEqualTo("약 4일");
        assertThat(estimates.findAll().getFirst().getMinPrice()).isEqualTo(240_000);
        assertThat(estimates.findAll().getFirst().getMaxPrice()).isEqualTo(380_000);
        assertThat(view.features()).extracting(EstimateView.FeatureRow::name)
                .containsExactly("회원 · 로그인", "예약하기", "예약금 결제", "관리자 예약 현황", "예약 알림");
        assertThat(view.recommendations().products()).extracting(p -> p.card().title()).containsExactly("Next.js 쇼핑몰 스타터");
        assertThat(view.recommendations().creators()).extracting(c -> c.card().nickname()).containsExactly("이서연");
    }

    @Test
    void runningTwiceAddsNothing() throws Exception {
        long before = users.count();
        loader.run(null);
        assertThat(users.count()).isEqualTo(before);
    }
}
