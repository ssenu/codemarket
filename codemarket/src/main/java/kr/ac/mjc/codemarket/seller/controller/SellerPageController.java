package kr.ac.mjc.codemarket.seller.controller;

import java.time.LocalDate;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.seller.service.SellerDashboardService;
import kr.ac.mjc.codemarket.seller.service.SettlementService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 판매자 대시보드(P01)와 정산(P03). 조회 전용이다. /seller/**는 SecurityConfig가 판매자만 들여보낸다. */
@Controller
public class SellerPageController {

    private final SellerDashboardService dashboard;
    private final SettlementService settlements;

    public SellerPageController(SellerDashboardService dashboard, SettlementService settlements) {
        this.dashboard = dashboard;
        this.settlements = settlements;
    }

    @GetMapping("/seller")
    public String dashboard(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", dashboard.dashboard(principal.getId()));
        return "seller/dashboard";
    }

    /** week는 상세를 볼 주에 속한 날짜(2026-11-16)다. 없으면 가장 가까운 지급 예정 주를 보여 준다. */
    @GetMapping("/seller/settlements")
    public String settlements(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate week,
            @AuthenticationPrincipal UserPrincipal principal, Model model) {
        model.addAttribute("page", settlements.page(principal.getId(), week));
        return "seller/settlements";
    }
}
