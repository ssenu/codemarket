package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.MilestoneStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.DeliveryRepository;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 마일스톤(스펙 7.5): 납품 → 수정 요청 → 수정 시작 → 다시 납품 → 승인, 마지막 승인으로 계약 완료. 역할, 순서, 납품 내용 검사, 화면 버튼. */
class MilestoneFlowTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private DeliveryRepository deliveries;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;
    private long roomId;
    private long contractId;
    private long first;
    private long second;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
        roomId = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        contractId = outsourcing.startedContract(roomId);
        List<Long> ids = tx.execute(status -> contract().getMilestones().stream().map(Milestone::getId).toList());
        first = ids.get(0);
        second = ids.get(1);
    }

    private Contract contract() {
        return contracts.findById(contractId).orElseThrow();
    }

    private long held() {
        Long held = tx.execute(status -> contract().heldAmount());
        return held;
    }

    private Milestone milestone(long id) {
        return tx.execute(status -> contract().getMilestones().stream().filter(m -> m.getId() == id).findFirst().orElseThrow());
    }

    private ResultActions deliver(User as, long milestoneId, String note, String link, Long fileId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("note", note);
        body.put("link", link);
        body.put("fileId", fileId);
        return mvc.perform(post("/api/milestones/" + milestoneId + "/deliver").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private ResultActions act(User as, long milestoneId, String action) throws Exception {
        return mvc.perform(post("/api/milestones/" + milestoneId + "/" + action).with(user(testUsers.principal(as))).with(csrf()));
    }

    private ResultActions revise(User as, long milestoneId, String reason) throws Exception {
        return mvc.perform(post("/api/milestones/" + milestoneId + "/request-revision").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("reason", reason))));
    }

    private List<String> notifications(String type) {
        return jdbc.queryForList("select concat(user_id, ' ', message) from notification where type = ? order by id", String.class, type);
    }

    private String page(User as) throws Exception {
        return mvc.perform(get("/contracts/" + contractId).with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void aStepIsDeliveredRevisedRedeliveredAndApprovedAndTheLastApprovalCompletesTheContract() throws Exception {
        deliver(seller, first, "설계 문서를 올렸습니다.", "https://example.com/plan", null).andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.DELIVERED);
        mvc.perform(get("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(client))))
                .andExpect(jsonPath("$.data[?(@.type == 'DELIVERY')].delivery.seq").value(1))
                .andExpect(jsonPath("$.data[?(@.type == 'DELIVERY')].delivery.link").value("https://example.com/plan"));
        assertThat(notifications("DELIVERY_SUBMITTED")).containsExactly(
                client.getId() + " 이서연님이 '설계' 단계를 납품했습니다. 7일 안에 승인하거나 수정을 요청해 주세요.");

        revise(client, first, "버튼 색을 바꿔 주세요").andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
        assertThat(deliveries.findByMilestoneIdOrderByIdAsc(first)).extracting(Delivery::getRevisionReason).containsExactly("버튼 색을 바꿔 주세요");
        assertThat(notifications("REVISION_REQUESTED")).containsExactly(seller.getId() + " 김민준님이 '설계' 단계의 수정을 요청했습니다.");

        act(seller, first, "start-revision").andExpect(status().isOk());
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        clock.advance(Duration.ofDays(1));
        deliver(seller, first, "색을 바꿨습니다.", null, null).andExpect(status().isOk());
        assertThat(milestone(first).getDeliveredAt()).isEqualTo(LocalDateTime.now(clock));

        act(client, first, "approve").andExpect(status().isOk());
        Milestone approved = milestone(first);
        assertThat(approved.getStatus()).isEqualTo(MilestoneStatus.APPROVED);
        assertThat(approved.getApprovedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(approved.isAutoApproved()).isFalse();
        assertThat(milestone(second).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);
        assertThat(held()).isEqualTo(400_000);

        deliver(seller, second, "완성본입니다.", null, null).andExpect(status().isOk());
        act(client, second, "approve").andExpect(status().isOk());

        Contract done = contract();
        assertThat(done.getStatus()).isEqualTo(ContractStatus.COMPLETED);
        assertThat(done.getCompletedAt()).isEqualTo(LocalDateTime.now(clock));
        assertThat(held()).isZero();
        assertThat(notifications("DELIVERY_APPROVED")).containsExactly(
                seller.getId() + " 김민준님이 '설계' 단계를 승인했습니다.",
                seller.getId() + " 김민준님이 '개발' 단계를 승인했습니다. 모든 단계가 승인되어 계약이 완료되었습니다.");
        assertThat(jdbc.queryForList("select body from message where room_id = ? and type = 'SYSTEM' order by id desc limit 1", String.class,
                roomId)).containsExactly("김민준님이 '개발' 단계를 승인했습니다. 단계 금액(₩400,000)은 제작자 정산으로 넘어갑니다. 모든 단계가 승인되어 계약이 완료되었습니다.");
    }

    @Test
    void eachStepBelongsToOneSide() throws Exception {
        User outsider = testUsers.create("outsider@example.com", "윤서준");

        deliver(client, first, "의뢰인이 납품", null, null).andExpect(status().isForbidden());
        deliver(outsider, first, "남이 납품", null, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("마일스톤을 찾을 수 없습니다."));
        deliver(seller, first, "납품", null, null).andExpect(status().isOk());
        act(seller, first, "approve").andExpect(status().isForbidden());
        revise(seller, first, "셀프 수정").andExpect(status().isForbidden());
        act(outsider, first, "approve").andExpect(status().isNotFound());
        revise(client, first, "고쳐 주세요").andExpect(status().isOk());
        act(client, first, "start-revision").andExpect(status().isForbidden());

        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.REVISION_REQUESTED);
    }

    @Test
    void stepsMustFollowTheOrder() throws Exception {
        act(client, first, "approve").andExpect(status().isConflict());
        revise(client, first, "아직 납품 전").andExpect(status().isConflict());
        act(seller, first, "start-revision").andExpect(status().isConflict());
        deliver(seller, second, "다음 단계 먼저", null, null).andExpect(status().isConflict());

        long draftRoom = outsourcing.requestRoom(client, seller, "다른 외주");
        long draft = outsourcing.draftContract(draftRoom);
        long draftStep = tx.execute(status -> contracts.findById(draft).orElseThrow().getMilestones().getFirst().getId());
        deliver(seller, draftStep, "결제 전 납품", null, null).andExpect(status().isConflict());
    }

    @Test
    void aDeliveryNeedsContentASafeLinkAndTheSellersOwnFile() throws Exception {
        long clientsFile = testProducts.productFile(client, "a.txt", "내용").getId();
        long sellersFile = testProducts.productFile(seller, "build.zip", "결과물").getId();

        deliver(seller, first, " ", " ", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("설명, 링크, 파일 중 하나는 있어야 합니다."));
        deliver(seller, first, null, "javascript:alert(1)", null).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("링크는 http:// 또는 https://로 시작하는 주소만 넣을 수 있습니다."));
        deliver(seller, first, null, null, clientsFile).andExpect(status().isBadRequest());
        revise(client, first, " ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("수정 요청 사유를 입력해 주세요."));
        assertThat(milestone(first).getStatus()).isEqualTo(MilestoneStatus.IN_PROGRESS);

        deliver(seller, first, null, null, sellersFile).andExpect(status().isOk());
        mvc.perform(get("/api/files/" + sellersFile + "/download").with(user(testUsers.principal(client)))).andExpect(status().isOk());
    }

    @Test
    void theContractPageOffersEachSideItsNextStep() throws Exception {
        assertThat(page(seller)).contains("data-milestone-open=\"deliver\"", "id=\"deliver-modal\"").doesNotContain("data-milestone-open=\"approve\"");
        assertThat(page(client)).doesNotContain("data-milestone-open=\"deliver\"", "data-milestone-open=\"approve\"");

        deliver(seller, first, "설계 문서", null, null).andExpect(status().isOk());
        assertThat(page(client)).contains("data-milestone-open=\"approve\"", "data-milestone-open=\"revision\"",
                "data-milestone-name=\"1. 설계\"", "data-milestone-amount=\"₩600,000\"", "납품물을 확인했고 요구사항을 충족함에 동의합니다.");
        assertThat(page(seller)).doesNotContain("data-milestone-open=\"approve\"", "data-milestone-open=\"deliver\"");

        revise(client, first, "고쳐 주세요").andExpect(status().isOk());
        assertThat(page(seller)).contains("data-milestone-action=\"start-revision\"", "수정 요청: 고쳐 주세요");
    }
}
