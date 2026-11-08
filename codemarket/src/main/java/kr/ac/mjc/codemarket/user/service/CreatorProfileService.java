package kr.ac.mjc.codemarket.user.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.markdown.MarkdownRenderer;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.model.Product;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.repository.ProductRepository;
import kr.ac.mjc.codemarket.market.repository.ProductRepository.RatingTotals;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.outsourcing.model.Contract;
import kr.ac.mjc.codemarket.outsourcing.model.ContractStatus;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import kr.ac.mjc.codemarket.outsourcing.repository.ContractRepository;
import kr.ac.mjc.codemarket.user.dto.CreatorProfile;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import kr.ac.mjc.codemarket.user.model.SellerType;
import kr.ac.mjc.codemarket.user.model.User;
import kr.ac.mjc.codemarket.user.repository.SellerProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 제작자 프로필(O01). 누구나 본다. 판매자가 아니거나 탈퇴한 회원은 제작자로 보이지 않도록 404다(스펙 6.4).
 * 외주 이력에는 의뢰인이 쓴 프로젝트 이름을 싣지 않고 분야, 기간, 금액대, 완료 시기만 보인다.
 * 판매 상품은 판매량 순 20개, 외주 이력은 최근 20건까지만 싣는다. 탭의 수와 평균 별점은 전체로 센다.
 */
@Service
public class CreatorProfileService {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy.MM");
    private static final Pattern WEB_URL = Pattern.compile("(?i)https?://\\S+");

    private final SellerProfileRepository sellers;
    private final ProductRepository products;
    private final MarketQueryService market;
    private final ContractRepository contracts;
    private final IssueStatsService issueStats;
    private final MarkdownRenderer markdown;

    public CreatorProfileService(SellerProfileRepository sellers, ProductRepository products, MarketQueryService market,
            ContractRepository contracts, IssueStatsService issueStats, MarkdownRenderer markdown) {
        this.sellers = sellers;
        this.products = products;
        this.market = market;
        this.contracts = contracts;
        this.issueStats = issueStats;
        this.markdown = markdown;
    }

    @Transactional(readOnly = true)
    public CreatorProfile profile(long userId, Long viewerId) {
        SellerProfile profile = sellers.findByUserId(userId)
                .filter(p -> p.getUser().isActive())
                .orElseThrow(() -> BusinessException.notFound("제작자를 찾을 수 없습니다."));
        User user = profile.getUser();
        List<Product> published = products.findTop20BySellerIdAndStatusOrderBySalesCountDescIdDesc(userId, ProductStatus.PUBLISHED);
        RatingTotals totals = products.ratingTotals(userId, ProductStatus.PUBLISHED);
        int ratingCount = totals.getRatingCount().intValue();
        BigDecimal ratingAvg = ratingCount == 0 ? null
                : new BigDecimal(totals.getRatingSum().toString()).divide(BigDecimal.valueOf(ratingCount), 1, RoundingMode.HALF_UP);
        List<CreatorProfile.History> history = contracts.findTop20BySellerIdAndStatusOrderByCompletedAtDesc(userId, ContractStatus.COMPLETED)
                .stream().map(CreatorProfileService::history).toList();

        return new CreatorProfile(userId, user.getNickname(), SellerCard.initialOf(user.getNickname()),
                user.getAvatarFile() == null ? null : "/files/" + user.getAvatarFile().getId(), profile.getHeadline(),
                profile.getSellerType() == SellerType.BUSINESS ? "사업자 판매자" : "개인 판매자", profile.isOutsourcingAvailable(),
                user.getCreatedAt().format(MONTH), priceRange(profile.getPriceMin(), profile.getPriceMax()), List.copyOf(profile.getTechStack()),
                markdown.render(profile.getBio()), safeUrl(profile.getPortfolioUrl()), ratingAvg, ratingCount, market.cards(published),
                products.countBySellerIdAndStatus(userId, ProductStatus.PUBLISHED),
                contracts.countBySellerIdAndStatus(userId, ContractStatus.COMPLETED),
                contracts.countBySellerIdAndStatus(userId, ContractStatus.IN_PROGRESS), history, issueStats.forSeller(userId),
                viewerId != null && viewerId == userId);
    }

    private static CreatorProfile.History history(Contract contract) {
        Platform platform = contract.getRequest() == null ? Platform.OTHER : contract.getRequest().getPlatform();
        long days = Duration.between(contract.getPaidAt(), contract.getCompletedAt()).toDays();
        long weeks = Math.max(1, (days + 6) / 7);
        return new CreatorProfile.History(platformLabel(platform) + " 외주",
                weeks + "주 · " + amountBand(contract.getTotal()) + " · " + contract.getCompletedAt().format(MONTH) + " 완료");
    }

    static String platformLabel(Platform platform) {
        return switch (platform) {
            case WEB -> "웹";
            case MOBILE -> "모바일 앱";
            case PC -> "PC 프로그램";
            case OTHER -> "기타";
        };
    }

    /** 3,800,000원은 "300만원대"다. 금액을 그대로 드러내지 않는다. */
    static String amountBand(long total) {
        long millions = total / 1_000_000;
        return millions == 0 ? "100만원 미만" : "%,d만원대".formatted(millions * 100);
    }

    static String priceRange(Long min, Long max) {
        if (min == null && max == null) {
            return "협의";
        }
        if (max == null) {
            return "₩%,d 이상".formatted(min);
        }
        if (min == null) {
            return "₩%,d 이하".formatted(max);
        }
        return "₩%,d ~ ₩%,d".formatted(min, max);
    }

    /** 포트폴리오 주소는 회원이 쓴 값이다. javascript: 같은 주소가 링크가 되지 않도록 http(s)만 남긴다. */
    static String safeUrl(String url) {
        return url != null && WEB_URL.matcher(url.strip()).matches() ? url.strip() : null;
    }
}
