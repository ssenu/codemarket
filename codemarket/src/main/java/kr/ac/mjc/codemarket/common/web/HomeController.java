package kr.ac.mjc.codemarket.common.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 다음 단계(마켓·구매)에서 인기 상품과 제작자를 채운다. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "home/index";
    }
}
