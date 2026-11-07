package kr.ac.mjc.codemarket.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

    public record SellerProfileRequest(
            @NotNull(message = "판매자 유형을 선택해 주세요.") SellerType sellerType,
            @NotBlank(message = "한 줄 소개를 입력해 주세요.") @Size(max = 60, message = "한 줄 소개는 60자까지 쓸 수 있습니다.") String headline,
            String bio,
            @Size(max = 500, message = "주소가 너무 깁니다.") String portfolioUrl,
            boolean outsourcingAvailable,
            Long priceMin,
            Long priceMax,
            @NotNull(message = "기술 스택을 입력해 주세요.") List<@NotBlank @Size(max = 50) String> techStack) {
    }

    public record WithdrawRequest(@NotBlank(message = "비밀번호를 입력해 주세요.") String password) {
    }
}
