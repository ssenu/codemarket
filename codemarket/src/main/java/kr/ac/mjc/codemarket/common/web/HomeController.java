package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import kr.ac.mjc.codemarket.user.service.SellerQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final MarketQueryService market;
    private final SellerQueryService sellers;

    public HomeController(MarketQueryService market, SellerQueryService sellers) {
        this.market = market;
        this.sellers = sellers;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("categories", market.categories());
        model.addAttribute("popularProducts", market.popularThisWeek(4));
        model.addAttribute("popularSellers", sellers.popular(3));
        return "home/index";
    }
}
