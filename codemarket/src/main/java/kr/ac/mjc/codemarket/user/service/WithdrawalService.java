package kr.ac.mjc.codemarket.user.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.order.model.OrderStatus;
import kr.ac.mjc.codemarket.order.repository.OrderRepository;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.OutsourcingRequest;
import kr.ac.mjc.codemarket.outsourcing.model.RequestStatus;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.outsourcing.repository.OutsourcingRequestRepository;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import kr.ac.mjc.codemarket.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 거래·계약·채팅 기록은 남기고 개인정보만 지운다. 실제 지급을 시작하면 미지급 정산 확인을 추가한다. */
@Service
public class WithdrawalService {

    private final UserRepository users;
    private final SellerProfileRepository sellers;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final ContractRepository contracts;
    private final OutsourcingRequestRepository requests;
    private final EmailTokenService emailTokens;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public WithdrawalService(UserRepository users, SellerProfileRepository sellers, ProductRepository products,
            OrderRepository orders, ContractRepository contracts, OutsourcingRequestRepository requests,
            EmailTokenService emailTokens, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.sellers = sellers;
        this.products = products;
        this.orders = orders;
        this.contracts = contracts;
        this.requests = requests;
        this.emailTokens = emailTokens;
        this.encoder = encoder;
        this.clock = clock;
    }

    /** 비밀번호가 없는 계정(구글로만 가입)이 탈퇴할 때 입력할 확인 문구. */
    public static final String CONFIRM_TEXT = "탈퇴합니다";

    @Transactional
    public void withdraw(long userId, String password) {
        withdraw(userId, password, null);
    }

    @Transactional
    public void withdraw(long userId, String password, String confirmText) {
        User user = users.findById(userId).orElseThrow(() -> BusinessException.notFound("회원을 찾을 수 없습니다."));
        if (user.hasPassword()) {
            if (password == null || password.isBlank()) {
                throw BusinessException.badRequest("비밀번호를 입력해 주세요.");
            }
            if (!encoder.matches(password, user.getPasswordHash())) {
                throw BusinessException.badRequest("비밀번호가 올바르지 않습니다.");
            }
        } else if (confirmText == null || !CONFIRM_TEXT.equals(confirmText.strip())) {
            throw BusinessException.badRequest("확인 문구(" + CONFIRM_TEXT + ")를 정확히 입력해 주세요.");
        }
        if (contracts.existsByStatusForUser(ContractStatus.IN_PROGRESS, userId)) {
            throw BusinessException.conflict("진행 중인 계약이 있어 탈퇴할 수 없습니다. 계약을 끝낸 뒤 다시 시도해 주세요.");
        }
        if (orders.existsByProduct_Seller_IdAndStatus(userId, OrderStatus.PAID)) {
            throw BusinessException.conflict("구매 확정 전인 판매 주문이 있어 탈퇴할 수 없습니다. 구매 확정 후 다시 시도해 주세요.");
        }

        products.findBySellerIdAndStatusIn(userId, List.of(ProductStatus.PUBLISHED, ProductStatus.IN_REVIEW))
                .forEach(Product::hideForWithdrawal);
        contracts.findByStatusInForUser(List.of(ContractStatus.DRAFT, ContractStatus.PENDING_PAYMENT), userId)
                .forEach(Contract::cancel);
        requests.findByClientIdAndStatus(userId, RequestStatus.OPEN).forEach(OutsourcingRequest::close);
        requests.findByTargetSellerIdAndStatus(userId, RequestStatus.OPEN).forEach(OutsourcingRequest::close);
        sellers.findByUserId(userId).ifPresent(SellerProfile::stopOutsourcing);
        String email = user.getEmail();
        user.withdraw(LocalDateTime.now(clock));
        emailTokens.revokePasswordResets(email);
    }
}
