package kr.ac.mjc.codemarket.outsourcing.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.EstimatePrefill;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.outsourcing.dto.RequestForm;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 외주 요청서 화면의 값. sellerId가 있으면 외주를 받을 수 있는 제작자여야 하고(OutsourcingTargets), estimateId가 있으면
 * AiEstimateQueryService.prefill로 설명, 플랫폼, 예상 금액을 미리 채운다(본인 것이거나 이 세션의 견적, 아니면 404).
 */
@Service
public class RequestFormService {

    private static final List<Platform> PLATFORMS = List.of(Platform.WEB, Platform.MOBILE, Platform.PC, Platform.OTHER);

    private final OutsourcingTargets targets;
    private final AiEstimateQueryService aiQueries;
    private final Clock clock;

    public RequestFormService(OutsourcingTargets targets, AiEstimateQueryService aiQueries, Clock clock) {
        this.targets = targets;
        this.aiQueries = aiQueries;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public RequestForm form(long viewerId, Long sellerId, Long estimateId, Collection<Long> sessionEstimateIds) {
        RequestForm.Target target = null;
        if (sellerId != null) {
            SellerProfile profile = targets.receivable(sellerId, viewerId);
            User seller = profile.getUser();
            target = new RequestForm.Target(seller.getId(), seller.getNickname(), SellerCard.initialOf(seller.getNickname()),
                    profile.getHeadline());
        }
        String today = LocalDate.now(clock).toString();
        if (estimateId == null) {
            return new RequestForm(target, null, "", null, null, null, PLATFORMS, today);
        }
        EstimatePrefill prefill = aiQueries.prefill(estimateId, viewerId, sessionEstimateIds);
        RequestForm.Estimate estimate = new RequestForm.Estimate(prefill.estimateId(), prefill.minPrice(), prefill.maxPrice(),
                "/ai/estimate?result=" + prefill.estimateId());
        return new RequestForm(target, estimate, prefill.input(), prefill.platform(), prefill.minPrice(), prefill.maxPrice(),
                PLATFORMS, today);
    }
}
