package kr.ac.mjc.codemarket.market.controller;

import java.util.List;
import kr.ac.mjc.codemarket.market.dto.MarketQuery;
import kr.ac.mjc.codemarket.market.service.MarketQueryService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class MarketController {

    private final MarketQueryService market;

    public MarketController(MarketQueryService market) {
        this.market = market;
    }

    /** 값은 문자열로 받아 MarketQuery가 걸러 낸다. 잘못된 주소도 오류 대신 빈 조건으로 보여 준다. */
    @GetMapping("/market")
    public String list(@RequestParam(required = false) String q,
            @RequestParam(required = false) List<String> category,
            @RequestParam(required = false) List<String> type,
            @RequestParam(required = false) String minPrice,
            @RequestParam(required = false) String maxPrice,
            @RequestParam(required = false) String free,
            @RequestParam(required = false) List<String> os,
            @RequestParam(required = false) List<String> tech,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String page,
            Model model) {
        MarketQuery query = MarketQuery.from(q, category, type, minPrice, maxPrice, os, tech, sort, page, free);
        model.addAttribute("market", market.search(query));
        return "market/list";
    }
}
