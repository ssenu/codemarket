package kr.ac.mjc.codemarket.common.web;

import java.util.List;
import kr.ac.mjc.codemarket.issue.service.IssueStatsService;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.user.dto.SellerCard;
import kr.ac.mjc.codemarket.user.service.SellerQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** 홈(S01). 랜딩(/)의 "둘러보기"와 로고가 여기로 온다. */
@Controller
public class HomeController {

    private final MarketQueryService market;
    private final SellerQueryService sellers;
    private final IssueStatsService issueStats;

    public HomeController(MarketQueryService market, SellerQueryService sellers, IssueStatsService issueStats) {
        this.market = market;
        this.sellers = sellers;
        this.issueStats = issueStats;
    }

    @GetMapping("/home")
    public String home(Model model) {
        model.addAttribute("categories", market.categories());
        model.addAttribute("popularProducts", market.popularThisWeek(4));
        List<SellerCard> popularSellers = sellers.popular(3);
        model.addAttribute("popularSellers", popularSellers);
        // 제작자 카드의 이슈 응답률. 카드 수와 관계없이 쿼리 한 번이다. 집계할 이슈가 없는 제작자는 값이 없다.
        model.addAttribute("sellerResponseRates", issueStats.responseRates(popularSellers.stream().map(SellerCard::userId).toList()));
        return "home/index";
    }
}
