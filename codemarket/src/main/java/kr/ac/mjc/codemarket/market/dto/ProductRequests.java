package kr.ac.mjc.codemarket.market.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import kr.ac.mjc.codemarket.market.model.LicenseTier;
import kr.ac.mjc.codemarket.market.model.LicenseTierType;
import kr.ac.mjc.codemarket.market.model.ProductCategory;
import kr.ac.mjc.codemarket.market.model.ProductType;

/** 숫자와 참·거짓도 감싼 타입으로 받는다. 원시 타입은 값이 빠졌을 때 Jackson 3이 이유 없는 400을 내기 때문이다. */
public final class ProductRequests {

    private ProductRequests() {
    }

    /** 등록과 수정에 같이 쓴다. type은 등록 때 필요하고, 수정 때는 비우거나 기존 값과 같아야 한다. */
    public record ProductRequest(
            ProductType type,
            @NotNull(message = "카테고리를 선택해 주세요.") ProductCategory category,
            @NotBlank(message = "제목을 입력해 주세요.") @Size(max = 60, message = "제목은 60자까지 쓸 수 있습니다.") String title,
            @NotBlank(message = "요약을 입력해 주세요.") @Size(max = 120, message = "요약은 120자까지 쓸 수 있습니다.") String summary,
            @NotBlank(message = "상세 설명을 입력해 주세요.") @Size(max = 20000, message = "상세 설명은 20,000자까지 쓸 수 있습니다.") String description,
            @Size(max = 500, message = "데모 주소가 너무 깁니다.")
            @Pattern(regexp = "https?://\\S+", message = "데모 주소는 http:// 또는 https://로 시작해야 합니다.") String demoUrl,
            @NotNull(message = "스크린샷 목록이 없습니다.") @Size(max = 10, message = "스크린샷은 10장까지 올릴 수 있습니다.") List<@NotNull Long> screenshotFileIds,
            @NotNull(message = "지원 OS 목록이 없습니다.") @Size(max = 6, message = "지원 OS가 너무 많습니다.") List<@NotNull String> operatingSystems,
            @NotNull(message = "기술 스택 목록이 없습니다.") @Size(max = 10, message = "기술 스택은 10개까지 넣을 수 있습니다.")
            List<@NotNull @Size(max = 50, message = "기술 스택 이름은 50자까지 쓸 수 있습니다.") String> techStack,
            @NotNull(message = "라이선스를 하나 이상 정해 주세요.") @Size(min = 1, max = 6, message = "라이선스를 하나 이상 정해 주세요.")
            List<@NotNull @Valid TierRequest> tiers) {

        public ProductRequest {
            title = title == null ? null : title.strip();
            summary = summary == null ? null : summary.strip();
            demoUrl = demoUrl == null || demoUrl.isBlank() ? null : demoUrl.strip();
            operatingSystems = cleanList(operatingSystems);
            techStack = cleanList(techStack);
        }

        /** 앞뒤 공백을 지우고, 빈 값과 중복을 뺀다. */
        private static List<String> cleanList(List<String> values) {
            if (values == null) {
                return null;
            }
            return values.stream().filter(Objects::nonNull).map(String::strip).filter(v -> !v.isEmpty()).distinct().toList();
        }
    }

    /** deviceLimit은 라이선스 키에만 쓰고, 비우면 무제한이다. */
    public record TierRequest(
            @NotNull(message = "라이선스 종류를 선택해 주세요.") LicenseTierType tier,
            @NotNull(message = "가격을 입력해 주세요.")
            @Min(value = 0, message = LicenseTier.PRICE_RULE)
            @Max(value = 100_000_000, message = "가격은 1억 원 이하로 입력해 주세요.") Long price,
            @Positive(message = "기기 수는 1대 이상이어야 합니다.") @Max(value = 1_000, message = "기기 수는 1,000대 이하로 입력해 주세요.") Integer deviceLimit) {
    }

    public record VersionRequest(
            @NotBlank(message = "버전을 입력해 주세요.") @Size(max = 30, message = "버전은 30자까지 쓸 수 있습니다.")
            @Pattern(regexp = "[0-9A-Za-z][0-9A-Za-z.+-]*", message = "버전은 영문, 숫자, 점(.), +, -로 입력해 주세요.") String version,
            @NotBlank(message = "변경 내용을 입력해 주세요.") @Size(max = 5000, message = "변경 내용은 5,000자까지 쓸 수 있습니다.") String changelog,
            @NotNull(message = "상품 파일을 올려 주세요.") Long fileId) {

        public VersionRequest {
            version = version == null ? null : version.strip();
        }
    }

    public record ProductCreated(long id) {
    }

    public record VersionCreated(long id, String version) {
    }
}
