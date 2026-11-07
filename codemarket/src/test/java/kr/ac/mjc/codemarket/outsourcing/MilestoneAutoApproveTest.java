package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneAutoApproveScheduler;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** 자동 처리(스펙 7.6): 납품 후 7일이 지난 DELIVERED 마일스톤을 매시 승인한다(auto_approved = true). 승인 시각은 납품 후 7일째다. */
class MilestoneAutoApproveTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private MilestoneService milestoneService;
    @Autowired
    private MilestoneAutoApproveScheduler scheduler;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long contractId;
    private long first;
    private long second;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        contractId = outsourcing.startedContract(outsourcing.requestRoom(client, seller, "미용실 예약 앱"));
        List<Long> ids = tx.execute(status -> contracts.findById(contractId).orElseThrow().getMilestones().stream().map(Milestone::getId).toList());
        first = ids.get(0);
        second = ids.get(1);
    }

    private Milestone milestone(long id) {
        return tx.execute(status -> contracts.findById(contractId).orElseThrow().getMilestones().stream()
                .filter(m -> m.getId() == id).findFirst().orElseThrow());
    }

    private void deliver(long milestoneId) {
        milestoneService.deliver(milestoneId, seller.getId(), new DeliverRequest("납품합니다.", null, null));
    }

    private List<String> approvals() {
        return jdbc.queryForList("select concat(user_id, ' ', message) from notification where type = 'DELIVERY_APPROVED' order by id",
                String.class);
    }

    @Test
    void aDeliveryLeftUnansweredForSevenDaysIsApprovedOnTheHour() {
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        deliver(first);

        clock.advance(Duration.ofDays(7).minusHours(1));
        scheduler.approveOverdueMilestones();
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.DELIVERED);

        clock.advance(Duration.ofHours(2));
        scheduler.approveOverdueMilestones();

        Milestone approved = milestone(first);
        assertThat(approved.getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(approved.isAutoApproved()).isTrue();
        assertThat(approved.getApprovedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        String message = "'설계' 단계가 납품 7일이 지나 자동으로 승인되었습니다.";
        assertThat(approvals()).containsExactly(seller.getId() + " " + message, client.getId() + " " + message);
        assertThat(jdbc.queryForObject("select count(*) from message where type = 'SYSTEM' and body = ?", Long.class, message)).isEqualTo(1);
    }

    @Test
    void theLastAutomaticApprovalCompletesTheContract() {
        deliver(first);
        milestoneService.approve(first, client.getId());
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        deliver(second);

        clock.advance(Duration.ofDays(8));

        assertThat(milestoneService.autoApproveOverdue()).isEqualTo(1);
        Contract done = contracts.findById(contractId).orElseThrow();
        assertThat(done.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(done.getCompletedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestoneService.autoApproveOverdue()).isZero();
    }

    @Test
    void aRevisionRequestStopsTheClockUntilTheNextDelivery() {
        deliver(first);
        milestoneService.requestRevision(first, client.getId(), "고쳐 주세요");

        clock.advance(Duration.ofDays(8));

        assertThat(milestoneService.autoApproveOverdue()).isZero();
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
    }

    private int call(String action, String body) throws Exception {
        var request = post("/api/milestones/" + first + "/" + action).with(user(testUsers.principal(client))).with(csrf());
        if (body != null) {
            request = request.contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    /** contract.js는 이 409 메시지의 "자동으로 승인되었습니다"를 보고 메시지를 보인 뒤 화면을 다시 불러온다(낡은 승인·수정 요청 버튼을 치운다). */
    @Test
    void theLateRevisionRefusalTellsTheClientTheMilestoneWasAutoApproved() throws Exception {
        deliver(first);
        clock.advance(Duration.ofDays(7).plusMinutes(30));

        mvc.perform(post("/api/milestones/" + first + "/request-revision").with(user(testUsers.principal(client))).with(csrf())
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content("{\"reason\":\"늦은 요청\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("자동으로 승인되었습니다")));
    }

    @Test
    void aRevisionRequestAfterTheDeadlineIsRefusedAndTheMilestoneIsAutoApproved() throws Exception {
        deliver(first);
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        clock.advance(Duration.ofDays(7).plusMinutes(30));

        assertThat(call("request-revision", "{\"reason\":\"늦은 요청\"}")).isEqualTo(409);

        Milestone m = milestone(first);
        assertThat(m.getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(m.isAutoApproved()).isTrue();
        assertThat(m.getApprovedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(milestoneService.autoApproveOverdue()).isZero();
        assertThat(approvals()).filteredOn(line -> line.startsWith(seller.getId() + " ")).hasSize(1);
    }

    @Test
    void approvingAfterTheDeadlineIsRecordedAsAnAutoApprovalAtTheDeadline() throws Exception {
        deliver(first);
        LocalDateTime deliveredAt = LocalDateTime.now(clock);
        clock.advance(Duration.ofDays(7).plusMinutes(30));

        assertThat(call("approve", null)).isEqualTo(200);

        Milestone m = milestone(first);
        assertThat(m.isAutoApproved()).isTrue();
        assertThat(m.getApprovedAt()).isEqualTo(deliveredAt.plusDays(7));
        assertThat(milestoneService.autoApproveOverdue()).isZero();
    }

    @Test
    void beforeTheDeadlineRevisionAndManualApprovalWorkAsBefore() throws Exception {
        deliver(first);
        clock.advance(Duration.ofDays(7).minusMinutes(30));
        assertThat(call("request-revision", "{\"reason\":\"고쳐 주세요\"}")).isEqualTo(200);
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);

        milestoneService.startRevision(first, seller.getId());
        deliver(first);
        LocalDateTime now = LocalDateTime.now(clock);
        clock.advance(Duration.ofDays(6));
        assertThat(call("approve", null)).isEqualTo(200);

        Milestone m = milestone(first);
        assertThat(m.isAutoApproved()).isFalse();
        assertThat(m.getApprovedAt()).isEqualTo(now.plusDays(6));
    }

    @Test
    void approvingByHandAndByTheJobAtTheSameMomentApprovesOnce() throws Exception {
        deliver(first);
        clock.advance(Duration.ofDays(7));

        List<Callable<Object>> race = List.of(
                () -> mvc.perform(post("/api/milestones/" + first + "/approve").with(user(testUsers.principal(client))).with(csrf()))
                        .andReturn().getResponse().getStatus(),
                () -> milestoneService.autoApproveOverdue());
        List<Object> results = Races.run(race);

        int httpStatus = (Integer) results.get(0);
        int jobApproved = (Integer) results.get(1);
        assertThat(httpStatus).isIn(200, 409);
        // 승인 시각이 납품 후 7일째인 지금은 둘 다 자동 승인 기록이므로, 승자는 상태 코드와 작업 건수로 가린다.
        assertThat((httpStatus == 200 ? 1 : 0) + jobApproved).isEqualTo(1);
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(milestone(first).isAutoApproved()).isTrue();
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(approvals()).filteredOn(line -> line.startsWith(seller.getId() + " ")).hasSize(1);
    }
}
