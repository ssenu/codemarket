package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.MilestoneRequests.DeliverRequest;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Proposal;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ProposalRepository;
import kr.ac.mjc.codemarket.outsourcing.service.MilestoneService;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/** 내 정보(U01)의 내 외주 탭: 의뢰한 계약과 맡은 계약, 지금 할 일, 올린 요청과 받은 제안 수, 보낸 제안. */
class MyOutsourcingTabTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private MilestoneService milestones;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private ProposalRepository proposals;
    @Autowired
    private TransactionTemplate tx;

    private String me(User as) throws Exception {
        return mvc.perform(get("/me").with(user(testUsers.principal(as)))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void theTabShowsContractsWithTheNextStepRequestsAndProposals() throws Exception {
        User client = testUsers.create("client@example.com", "김민준");
        User seller = testUsers.createSeller("seller@example.com", "이서연");
        User other = testUsers.createSeller("other@example.com", "박지훈");
        long draftRoom = outsourcing.requestRoom(client, seller, "미용실 예약 앱");
        long draft = outsourcing.draftContract(draftRoom);
        long startedRoom = outsourcing.requestRoom(client, seller, "관리자 웹");
        long started = outsourcing.startedContract(startedRoom);
        long firstStep = tx.execute(status -> contracts.findById(started).orElseThrow().getMilestones().stream().map(Milestone::getId)
                .findFirst().orElseThrow());
        milestones.deliver(firstStep, seller.getId(), new DeliverRequest("설계 문서", null, null));
        long board = requestService.create(client.getId(), new CreateRequest("헬스장 출석 앱", "QR 출석", Platform.MOBILE, 4_000_000L,
                6_000_000L, null, null, null), List.of()).id();
        tx.executeWithoutResult(status -> {
            OutsourcingRequest request = requests.findById(board).orElseThrow();
            proposals.save(new Proposal(request, other, 4_500_000, "8주 안에 끝낼 수 있습니다."));
        });

        String clientView = me(client);
        assertThat(clientView).contains("data-tab=\"outsourcing\"", "href=\"#outsourcing\"", "/css/mypage.css", "미용실 예약 앱", "관리자 웹",
                        "의뢰 · 제작자 이서연", "계약서 서명 필요", "승인 대기 · D-7", "href=\"/contracts/" + draft + "\"",
                        "href=\"/chat/" + startedRoom + "\"", "₩1,000,000", "승인한 단계 0 / 2",
                        "내가 올린 요청", "공개 요청 · 모집 중", "헬스장 출석 앱", "받은 제안 1건", "예산 ₩4,000,000 ~ ₩6,000,000",
                        "지정 요청 · 매칭 완료", "href=\"/outsourcing/" + board + "\"")
                .doesNotContain("내가 보낸 제안", "아직 외주가 없습니다.");

        assertThat(me(seller)).contains("제작 · 의뢰인 김민준", "의뢰인 확인 중", "계약서 서명 필요").doesNotContain("내가 올린 요청");
        assertThat(me(other)).contains("내가 보낸 제안", "헬스장 출석 앱", "₩4,500,000", "검토 중");
    }

    @Test
    void anEmptyTabSuggestsWhereToStart() throws Exception {
        assertThat(me(testUsers.create("new@example.com", "새 회원")))
                .contains("아직 외주가 없습니다.", "href=\"/outsourcing/new\"", "href=\"/creators\"");
    }
}
