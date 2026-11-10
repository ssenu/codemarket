package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import kr.ac.mjc.codemarket.user.model.SellerType;

public final class MeRequests {

    private MeRequests() {
    }

    public record ProfileRequest(
            @NotBlank(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.") String nickname,
            @Size(max = 120, message = "한 줄 소개는 120자까지 쓸 수 있습니다.") String bio,
            Long avatarFileId) {
        public ProfileRequest {
            nickname = nickname == null ? null : nickname.strip();
        }
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "현재 비밀번호를 입력해 주세요.") String currentPassword,
            @NotBlank(message = "새 비밀번호를 입력해 주세요.") String newPassword) {
    }

    /** 포트폴리오 주소는 비우거나 http(s) 주소만 받는다. O01은 http(s) 주소만 링크로 그리므로, 저장할 때 알려 준다. */
    public record SellerProfileRequest(
            @NotNull(message = "판매자 유형을 선택해 주세요.") SellerType sellerType,
            @NotBlank(message = "한 줄 소개를 입력해 주세요.") @Size(max = 60, message = "한 줄 소개는 60자까지 쓸 수 있습니다.") String headline,
            String bio,
            @Size(max = 500, message = "주소가 너무 깁니다.")
            @Pattern(regexp = "(?i)https?://\\S+", message = "포트폴리오 주소는 http:// 또는 https://로 시작하는 주소로 써 주세요.") String portfolioUrl,
            boolean outsourcingAvailable,
            Long priceMin,
            Long priceMax,
            @NotNull(message = "기술 스택을 입력해 주세요.") List<@NotBlank @Size(max = 50) String> techStack) {
        public SellerProfileRequest {
            portfolioUrl = portfolioUrl == null || portfolioUrl.isBlank() ? null : portfolioUrl.strip();
        }
    }

    /** 비밀번호가 있는 계정은 password, 구글로만 가입해 비밀번호가 없는 계정은 확인 문구(confirmText)로 확인한다(WithdrawalService). */
    public record WithdrawRequest(String password, String confirmText) {
    }
}
