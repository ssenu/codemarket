package kr.ac.mjc.codemarket.common.web;

import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 모든 템플릿에서 쓰는 값. 공통 레이아웃이 읽는다. */
@ControllerAdvice
public class GlobalModelAdvice {

    private final AppProperties properties;

    public GlobalModelAdvice(AppProperties properties) {
        this.properties = properties;
    }

    @ModelAttribute("appName")
    public String appName() {
        return properties.name();
    }

    @ModelAttribute("currentUser")
    public UserPrincipal currentUser(@AuthenticationPrincipal UserPrincipal principal) {
        return principal;
    }
}
