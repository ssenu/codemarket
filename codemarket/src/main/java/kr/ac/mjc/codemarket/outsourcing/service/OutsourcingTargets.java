package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.Optional;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Component;

/**
 * 외주 요청과 문의를 받을 수 있는 판매자인지 한곳에서 정한다(스펙 6.4). 판매자가 아니거나 탈퇴한 회원은 제작자로 보이지 않으므로 404다.
 * 호출하는 쪽의 트랜잭션 안에서 쓴다.
 */
@Component
public class OutsourcingTargets {

    private final SellerProfileRepository sellers;

    public OutsourcingTargets(SellerProfileRepository sellers) {
        this.sellers = sellers;
    }

    /** 외주 요청을 받을 수 있는 제작자: 활동 중인 판매자이고 외주 받기를 켰으며 요청하는 사람 본인이 아니다. */
    public SellerProfile receivable(long sellerId, long clientId) {
        SellerProfile profile = activeSeller(sellerId);
        if (sellerId == clientId) {
            throw BusinessException.forbidden("본인에게는 외주를 요청할 수 없습니다.");
        }
        if (!profile.isOutsourcingAvailable()) {
            throw BusinessException.conflict("지금은 외주를 받지 않는 제작자입니다.");
        }
        return profile;
    }

    /** 문의를 받을 수 있는 판매자: 활동 중인 판매자. 외주 받기를 껐어도 상품 문의는 받는다. */
    public SellerProfile activeSeller(long sellerId) {
        return findActiveSeller(sellerId).orElseThrow(() -> BusinessException.notFound("제작자를 찾을 수 없습니다."));
    }

    /**
     * 활동 중인 판매자의 프로필. 판매자가 아니거나 탈퇴한 회원이면 비어 있다. "활동 중인 판매자" 규칙은 이 메서드 한곳에 둔다.
     * 받는 쪽(activeSeller)은 비어 있으면 404이고, 제안하는 쪽(RequestBoardService.propose)은 본인 상태이므로 403이다.
     */
    public Optional<SellerProfile> findActiveSeller(long sellerId) {
        return sellers.findByUserId(sellerId).filter(profile -> profile.getUser().isActive());
    }
}
