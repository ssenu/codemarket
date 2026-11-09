package kr.ac.mjc.codemarket.market.dto;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductStatus;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 등록 화면의 선택지와 화면에 보여 줄 이름. 판매자 화면과 마켓 화면이 같은 값을 쓴다. */
public final class ProductOptions {

    /** 지원 OS는 이 목록에서만 고른다. 마켓의 OS 필터도 이 목록을 쓴다. */
    public static final List<String> OPERATING_SYSTEMS = List.of("Windows", "macOS", "Linux", "Web", "Android", "iOS");

    /** 가격 표시. 0원은 "무료", 그 밖에는 "₩29,000". 카드·상세·구매 내역 등 모든 화면이 이 한 곳을 쓴다. */
    public static String priceLabel(long price) {
        return price == 0 ? "무료" : "₩" + String.format(Locale.ROOT, "%,d", price);
    }

    public record TierOption(LicenseTierType tier, Integer deviceLimit, String label, String description) {
    }

    private static final List<TierOption> KEY_TIERS = List.of(
            new TierOption(LicenseTierType.KEY, 1, "라이선스 키 · 1대", "기기 1대에서 사용할 수 있습니다."),
            new TierOption(LicenseTierType.KEY, 3, "라이선스 키 · 3대", "기기 3대에서 사용할 수 있습니다. 팀 사용에 알맞습니다."),
            new TierOption(LicenseTierType.KEY, null, "라이선스 키 · 무제한", "기기 수 제한 없이 사용할 수 있습니다."));

    private static final List<TierOption> SOURCE_TIERS = List.of(
            new TierOption(LicenseTierType.PERSONAL, null, "개인용", "개인·비상업 목적으로 사용합니다. 재배포할 수 없습니다."),
            new TierOption(LicenseTierType.COMMERCIAL, null, "상업용", "상업 프로젝트 1개에 쓸 수 있습니다. 결과물은 팔 수 있지만 소스는 재배포할 수 없습니다."),
            new TierOption(LicenseTierType.EXTENDED, null, "확장", "여러 프로젝트와 SaaS 운영에 쓰고 재배포할 수 있습니다. 원본만 따로 팔 수는 없습니다."));

    private ProductOptions() {
    }

    public static List<TierOption> tiersFor(ProductType type) {
        return type == ProductType.EXECUTABLE ? KEY_TIERS : SOURCE_TIERS;
    }

    public static String tierLabel(LicenseTierType tier, Integer deviceLimit) {
        if (tier == LicenseTierType.KEY) {
            return deviceLimit == null ? "라이선스 키 · 무제한" : "라이선스 키 · " + deviceLimit + "대";
        }
        return option(tier, null).label();
    }

    public static String tierDescription(LicenseTierType tier, Integer deviceLimit) {
        TierOption option = option(tier, deviceLimit);
        if (option != null) {
            return option.description();
        }
        return "기기 " + deviceLimit + "대에서 사용할 수 있습니다.";
    }

    private static TierOption option(LicenseTierType tier, Integer deviceLimit) {
        for (TierOption option : tier == LicenseTierType.KEY ? KEY_TIERS : SOURCE_TIERS) {
            if (option.tier() == tier && Objects.equals(option.deviceLimit(), deviceLimit)) {
                return option;
            }
        }
        return null;
    }

    public static String typeLabel(ProductType type) {
        return type == ProductType.EXECUTABLE ? "실행파일" : "소스코드";
    }

    /** 실행파일은 라이선스 키, 소스코드는 라이선스 번호라고 부른다. */
    public static String keyLabel(ProductType type) {
        return type == ProductType.EXECUTABLE ? "라이선스 키" : "라이선스 번호";
    }

    public static String statusLabel(ProductStatus status) {
        return switch (status) {
            case DRAFT -> "임시 저장";
            case IN_REVIEW -> "심사 중";
            case PUBLISHED -> "공개";
            case HIDDEN -> "숨김";
            case REJECTED -> "반려";
        };
    }

    /** 스크린샷이 없을 때 카드에 보여 줄 그림의 아이콘 이름(icons.svg의 i-이름). 홈의 카테고리 아이콘과 같다. */
    public static String categoryIcon(ProductCategory category) {
        return switch (category) {
            case AUTOMATION -> "cat-automation";
            case WEB_TEMPLATE -> "cat-web";
            case GAME -> "cat-game";
            case UTILITY -> "cat-utility";
            case PLUGIN -> "cat-plugin";
            case MOBILE -> "cat-mobile";
            case AI_DATA -> "cat-ai";
            case ETC -> "cat-etc";
        };
    }
}
