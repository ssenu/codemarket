package kr.ac.mjc.codemarket.creator.controller;

import kr.ac.mjc.codemarket.creator.service.CreatorListService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 제작자 목록(O05). 공개 페이지다(SecurityConfig의 /creators). 카드를 누르면 제작자 프로필 /creators/{userId}로 간다. */
@Controller
public class CreatorListController {

    private final CreatorListService creators;

    public CreatorListController(CreatorListService creators) {
        this.creators = creators;
    }

    @GetMapping("/creators")
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) String tech,
            @RequestParam(defaultValue = "false") boolean available, @RequestParam(defaultValue = "1") int page, Model model) {
        model.addAttribute("creators", creators.list(q, tech, available, page));
        return "creator/list";
    }
}
