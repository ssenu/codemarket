package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.outsourcing.dto.OutsourcingRequests.CreateRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.service.OutsourcingRequestService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.Races;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** "문의하기"(스펙 7.5): 요청 없는 방은 의뢰인과 판매자 사이에 하나만 두고 다시 쓴다. 동시에 눌러도 하나다. */
class InquiryRoomTest extends IntegrationTestBase {

    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private OutsourcingRequestService requestService;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private TransactionTemplate tx;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "박지훈");
    }

    private ResultActions inquire(User as, long sellerId, Long productId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("sellerId", sellerId);
        body.put("productId", productId);
        return mvc.perform(post("/api/chat/rooms").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private static long roomId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.roomId"))
                .longValue();
    }

    private List<String> messages(long roomId) {
        return jdbc.queryForList("select concat(type, '|', body) from message where room_id = ? order by id", String.class, roomId);
    }

    @Test
    void anInquiryOpensOneRoomPerClientAndSellerAndReusesIt() throws Exception {
        Product product = testProducts.published(seller, "ExcelBot Pro", 29_000);

        long first = roomId(inquire(client, seller.getId(), product.getId()).andExpect(status().isOk()));
        ResultActions again = inquire(client, seller.getId(), null).andExpect(status().isOk());

        assertThat(roomId(again)).isEqualTo(first);
        again.andExpect(jsonPath("$.data.url").value("/chat/" + first));
        assertThat(messages(first)).containsExactly("SYSTEM|'ExcelBot Pro' 상품 문의로 대화를 시작했습니다.");
        tx.executeWithoutResult(status -> assertThat(rooms.findById(first).orElseThrow().getRequest()).isNull());

        long requestRoom = requestService.create(client.getId(), new CreateRequest("외주", "내용", Platform.WEB, null, null, null,
                seller.getId(), null), List.of()).roomId();
        assertThat(requestRoom).isNotEqualTo(first);
        assertThat(roomId(inquire(client, seller.getId(), null))).isEqualTo(first);
    }

    @Test
    void inquiriesSentAtTheSameMomentStillOpenOneRoom() throws Exception {
        List<Callable<Long>> clicks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            clicks.add(() -> roomId(inquire(client, seller.getId(), null).andExpect(status().isOk())));
        }

        List<Long> roomIds = Races.run(clicks);

        assertThat(roomIds).containsOnly(roomIds.getFirst());
        assertThat(rooms.count()).isEqualTo(1);
        assertThat(messages(roomIds.getFirst())).hasSize(1);
    }

    /** 두 판매자가 서로에게 처음 문의하면 두 방(서로 의뢰인·판매자가 바뀐)이 생긴다. 회원 행을 id 순으로 잠그므로 교착(409)이 없다. */
    @Test
    void twoSellersOpeningFirstInquiriesToEachOtherAtTheSameMomentBothGetARoom() throws Exception {
        for (int round = 0; round < 5; round++) {
            User a = testUsers.createSeller("a" + round + "@example.com", "판매자가" + round);
            User b = testUsers.createSeller("b" + round + "@example.com", "판매자나" + round);

            List<Integer> statuses = Races.run(List.<Callable<Integer>>of(
                    () -> inquire(a, b.getId(), null).andReturn().getResponse().getStatus(),
                    () -> inquire(b, a.getId(), null).andReturn().getResponse().getStatus()));

            assertThat(statuses).as("round %d", round).containsExactly(200, 200);
            assertThat(rooms.findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(a.getId(), b.getId())).isPresent();
            assertThat(rooms.findFirstByClientIdAndSellerIdAndRequestIsNullOrderByIdAsc(b.getId(), a.getId())).isPresent();
        }
        assertThat(rooms.count()).isEqualTo(10);
        assertThat(jdbc.queryForObject("select count(*) from message", Long.class)).isEqualTo(10);
    }

    @Test
    void inquiriesNeedAnActiveSellerOtherThanYourself() throws Exception {
        User plain = testUsers.create("plain@example.com", "회원");
        User leaving = testUsers.createSeller("leaving@example.com", "떠난 판매자");
        withdrawals.withdraw(leaving.getId(), TestUsers.PASSWORD);
        User off = testUsers.createSeller("off@example.com", "쉬는 판매자");
        tx.executeWithoutResult(status -> sellers.findByUserId(off.getId()).ifPresent(SellerProfile::stopOutsourcing));

        inquire(client, plain.getId(), null).andExpect(status().isNotFound());
        inquire(client, leaving.getId(), null).andExpect(status().isNotFound());
        inquire(seller, seller.getId(), null).andExpect(status().isForbidden());
        assertThat(rooms.count()).isZero();

        // 외주 받기를 껐어도 상품 문의는 받는다.
        inquire(client, off.getId(), null).andExpect(status().isOk());
    }

    @Test
    void theTitleOfAProductThatIsNotPublicIsNotWrittenIntoTheRoom() throws Exception {
        Product hidden = testProducts.published(seller, ProductType.SOURCE, ProductCategory.AUTOMATION, "숨긴 상품", 10_000, Product::hide);
        Product othersProduct = testProducts.published(testUsers.createSeller("other@example.com", "정하은"), "남의 상품", 10_000);

        long room = roomId(inquire(client, seller.getId(), hidden.getId()).andExpect(status().isOk()));
        long second = roomId(inquire(testUsers.create("c2@example.com", "윤서준"), seller.getId(), othersProduct.getId())
                .andExpect(status().isOk()));

        assertThat(messages(room)).containsExactly("SYSTEM|문의로 대화를 시작했습니다.");
        assertThat(messages(second)).containsExactly("SYSTEM|문의로 대화를 시작했습니다.");
    }
}
