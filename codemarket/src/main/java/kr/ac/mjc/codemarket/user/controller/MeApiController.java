package kr.ac.mjc.codemarket.user.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import kr.ac.mjc.codemarket.common.api.ApiResponse;
import kr.ac.mjc.codemarket.common.security.PrincipalRefresher;
import kr.ac.mjc.codemarket.common.security.SessionTerminator;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ChangePasswordRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.ProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.SellerProfileRequest;
import kr.ac.mjc.codemarket.user.dto.MeRequests.WithdrawRequest;
import kr.ac.mjc.codemarket.user.service.AccountService;
import kr.ac.mjc.codemarket.user.service.ProfileService;
import kr.ac.mjc.codemarket.user.service.WithdrawalService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeApiController {

    private final ProfileService profiles;
    private final AccountService accounts;
    private final WithdrawalService withdrawals;
    private final PrincipalRefresher principalRefresher;
    private final SessionTerminator sessions;

    public MeApiController(ProfileService profiles, AccountService accounts, WithdrawalService withdrawals,
            PrincipalRefresher principalRefresher, SessionTerminator sessions) {
        this.profiles = profiles;
        this.accounts = accounts;
        this.withdrawals = withdrawals;
        this.principalRefresher = principalRefresher;
        this.sessions = sessions;
    }

    @PatchMapping("/profile")
    public ApiResponse<Void> updateProfile(@Valid @RequestBody ProfileRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http, HttpServletResponse response) {
        profiles.updateProfile(principal.getId(), request);
        principalRefresher.refresh(http, response, principal.getEmail());
        return ApiResponse.ok();
    }

    @PatchMapping("/password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http) {
        accounts.changePassword(principal.getId(), request.currentPassword(), request.newPassword(), http.getSession().getId());
        return ApiResponse.ok();
    }

    @PostMapping("/seller-profile")
    public ApiResponse<Void> registerSeller(@Valid @RequestBody SellerProfileRequest request, @AuthenticationPrincipal UserPrincipal principal,
            HttpServletRequest http, HttpServletResponse response) {
        profiles.registerSeller(principal.getId(), request);
        principalRefresher.refresh(http, response, principal.getEmail());
        return ApiResponse.ok();
    }

    @PatchMapping("/seller-profile")
    public ApiResponse<Void> updateSeller(@Valid @RequestBody SellerProfileRequest request, @AuthenticationPrincipal UserPrincipal principal) {
        profiles.updateSeller(principal.getId(), request);
        return ApiResponse.ok();
    }

    @DeleteMapping
    public ApiResponse<Void> withdraw(@Valid @RequestBody WithdrawRequest request, @AuthenticationPrincipal UserPrincipal principal,
            Authentication authentication, HttpServletRequest http, HttpServletResponse response) {
        withdrawals.withdraw(principal.getId(), request.password(), request.confirmText());
        sessions.expireSessions(principal.getId(), null);
        new SecurityContextLogoutHandler().logout(http, response, authentication);
        return ApiResponse.ok();
    }
}
