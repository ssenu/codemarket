package kr.ac.mjc.codemarket.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.mjc.codemarket.support.Signatures;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;
import kr.ac.mjc.codemarket.market.repository.LicenseTierRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.Order;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ChatRoomRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.QuoteRepository;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestUsers;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.SellerProfileRequest;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.model.UserStatus;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import kr.ac.mjc.codemarket.user.service.EmailTokenService;
import kr.ac.mjc.codemarket.user.service.ProfileService;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class WithdrawalTest extends IntegrationTestBase {

    private static final String EMAIL = "seller@example.com";

    @Autowired
    private UserRepository users;
    @Autowired
    private SellerProfileRepository sellers;
    @Autowired
    private ProductRepository products;
    @Autowired
    private LicenseTierRepository tiers;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ChatRoomRepository rooms;
    @Autowired
    private QuoteRepository quotes;
    @Autowired
    private ContractRepository contracts;
    @Autowired
    private OutsourcingRequestRepository requests;
    @Autowired
    private WithdrawalService withdrawals;
    @Autowired
    private ProfileService profiles;
    @Autowired
    private EmailTokenService emailTokens;

    private User seller;
    private User buyer;
    private MockHttpSession session;

    @BeforeEach
    void setUp() throws Exception {
        seller = testUsers.createSeller(EMAIL, "판매자");
        buyer = testUsers.create("buyer@example.com", "구매자");
        session = loginSession(EMAIL, TestUsers.PASSWORD);
    }

    private ResultActions withdraw(String password) throws Exception {
        return mvc.perform(delete("/api/me").session(session).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("password", password))));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private Product publishedProduct() {
        Product product = new Product(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "상품", "요약", "설명");
        product.submit(true, now());
        return products.save(product);
    }

    private Contract contract() {
        ChatRoom room = rooms.save(new ChatRoom(buyer, seller, null));
        Quote quote = quotes.save(new Quote(room, seller, 1_000_000, "[]", 1, "앱"));
        return contracts.save(Contract.fromQuote(quote, room, "계약", "약관",
                List.of(new QuoteMilestone("단계", "", 1_000_000, LocalDate.of(2026, 12, 1)))));
    }

    private void payContract(Contract contract) {
        contract.agree(buyer.getId(), Signatures.drawn(), now());
        contract.agree(seller.getId(), Signatures.drawn(), now());
        contract.markPaid(new BigDecimal("0.10"), now());
        contracts.save(contract);
    }

    @Test
    void resetLinkIssuedBeforeWithdrawalNoLongerWorks() throws Exception {
        emailTokens.issuePasswordReset(EMAIL, "127.0.0.1");
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("/password/reset\\?token=([\\w-]+)")
                .matcher(mail.lastTo(EMAIL).text());
        assertThat(matcher.find()).isTrue();
        String token = matcher.group(1);

        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        assertThatThrownBy(() -> emailTokens.consumePasswordReset(token)).isInstanceOf(BusinessException.class);
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        withdraw("wrong-password1").andExpect(status().isBadRequest());
        assertThat(users.findById(seller.getId()).orElseThrow().isActive()).isTrue();
    }

    @Test
    void contractInProgressBlocksWithdrawal() throws Exception {
        payContract(contract());
        withdraw(TestUsers.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("진행 중인 계약이 있어 탈퇴할 수 없습니다. 계약을 끝낸 뒤 다시 시도해 주세요."));
    }

    @Test
    void unconfirmedSaleBlocksWithdrawal() throws Exception {
        Product product = publishedProduct();
        LicenseTier tier = tiers.save(new LicenseTier(product, LicenseTierType.KEY, 29_000, 1));
        Order order = new Order(buyer, tier);
        order.pay(new BigDecimal("0.15"), now());
        orders.save(order);

        withdraw(TestUsers.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("구매 확정 전인 판매 주문이 있어 탈퇴할 수 없습니다. 구매 확정 후 다시 시도해 주세요."));
    }

    @Test
    void withdrawalRemovesPersonalDataButKeepsTheRow() throws Exception {
        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        User withdrawn = users.findById(seller.getId()).orElseThrow();
        assertThat(withdrawn.getStatus()).isEqualTo(UserStatus.WITHDRAWN);
        assertThat(withdrawn.getEmail()).isNull();
        assertThat(withdrawn.getPasswordHash()).isNull();
        assertThat(withdrawn.getNickname()).isEqualTo(User.WITHDRAWN_NICKNAME);
        assertThat(withdrawn.getWithdrawnAt()).isNotNull();
    }

    @Test
    void withdrawalEndsAllSessionsAndBlocksLogin() throws Exception {
        MockHttpSession otherDevice = loginSession(EMAIL, TestUsers.PASSWORD);

        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        mvc.perform(get("/me").session(otherDevice)).andExpect(redirectedUrl("/login?expired"));
        mvc.perform(post("/login").param("email", EMAIL).param("password", TestUsers.PASSWORD).with(csrf()))
                .andExpect(unauthenticated());
    }

    @Test
    void sameEmailCanJoinAgain() throws Exception {
        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        mvc.perform(post("/api/auth/join").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", EMAIL, "nickname", "새판매자", "password", "password12",
                                "termsAgreed", true, "privacyAgreed", true, "ageConfirmed", true, "marketingAgreed", false))))
                .andExpect(status().isOk());

        mvc.perform(post("/login").param("email", EMAIL).param("password", "password12").with(csrf()))
                .andExpect(authenticated());
    }

    @Test
    void withdrawalHidesProductsCancelsDraftsAndClosesRequests() throws Exception {
        Product published = publishedProduct();
        Product inReview = new Product(seller, ProductType.EXECUTABLE, ProductCategory.UTILITY, "심사 중", "요약", "설명");
        inReview.submit(false, now());
        products.save(inReview);
        Contract draft = contract();
        OutsourcingRequest open = requests.save(new OutsourcingRequest(seller, null, "요청", "본문", Platform.WEB, null, null, null, null));

        withdraw(TestUsers.PASSWORD).andExpect(status().isOk());

        assertThat(products.findById(published.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.HIDDEN);
        assertThat(products.findById(inReview.getId()).orElseThrow().getStatus()).isEqualTo(ProductStatus.HIDDEN);
        assertThat(contracts.findById(draft.getId()).orElseThrow().getStatus()).isEqualTo(ContractStatus.CANCELLED);
        assertThat(requests.findById(open.getId()).orElseThrow().getStatus()).isEqualTo(RequestStatus.CLOSED);
        assertThat(sellers.findByUserId(seller.getId()).orElseThrow().isOutsourcingAvailable()).isFalse();
    }

    private static SellerProfileRequest sellerRequest() {
        return new SellerProfileRequest(SellerType.INDIVIDUAL, "웹 개발", "소개", null, true, null, null, List.of("Java"));
    }

    @Test
    void withdrawnUserCannotChangeProfileOrRegisterAsSeller() {
        withdrawals.withdraw(buyer.getId(), TestUsers.PASSWORD);

        assertThatThrownBy(() -> profiles.updateProfile(buyer.getId(), new ProfileRequest("새닉네임", "소개", null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> profiles.registerSeller(buyer.getId(), sellerRequest()))
                .isInstanceOf(BusinessException.class);

        assertThat(users.findById(buyer.getId()).orElseThrow().getNickname()).isEqualTo(User.WITHDRAWN_NICKNAME);
        assertThat(sellers.existsByUserId(buyer.getId())).isFalse();
    }

    @Test
    void withdrawnSellerCannotUpdateSellerProfile() {
        withdrawals.withdraw(seller.getId(), TestUsers.PASSWORD);

        assertThatThrownBy(() -> profiles.updateSeller(seller.getId(), sellerRequest()))
                .isInstanceOf(BusinessException.class);
        assertThat(users.findById(seller.getId()).orElseThrow().getNickname()).isEqualTo(User.WITHDRAWN_NICKNAME);
    }
}
