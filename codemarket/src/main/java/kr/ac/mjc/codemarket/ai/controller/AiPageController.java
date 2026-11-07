package kr.ac.mjc.codemarket.ai.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import kr.ac.mjc.codemarket.ai.dto.EstimateView;
import kr.ac.mjc.codemarket.ai.service.AiEstimateQueryService;
import kr.ac.mjc.codemarket.ai.service.AiEstimateService;
import kr.ac.mjc.codemarket.common.config.AppProperties;
import kr.ac.mjc.codemarket.common.security.UserPrincipal;
import kr.ac.mjc.codemarket.outsourcing.model.Platform;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * A01 AI 견적(스펙 8.1). 입력 폼과 결과가 한 화면이다.
 * <ul>
 *   <li>/ai/estimate: 누구나. ?result={id}면 본인 것이거나 이 세션에서 만든 견적을, ?sample이면 고정 예시를 폼 아래에 보인다.</li>
 *   <li>/ai/estimate/{id}: 로그인한 회원 본인의 저장된 견적(SecurityConfig가 로그인을 요구한다).</li>
 * </ul>
 * 견적 요청은 ai-estimate.js가 POST /api/ai/estimates로 보내고, 응답의 주소로 옮겨 간다.
 */
@Controller
public class AiPageController {

    /** 칩 순서. "잘 모르겠어요"는 템플릿이 따로 그린다(값 없음). */
    private static final List<Platform> PLATFORMS = List.of(Platform.WEB, Platform.MOBILE, Platform.PC, Platform.OTHER);

    private final AiEstimateService estimates;
    private final AiEstimateQueryService queries;
    private final AppProperties properties;

    public AiPageController(AiEstimateService estimates, AiEstimateQueryService queries, AppProperties properties) {
        this.estimates = estimates;
        this.queries = queries;
        this.properties = properties;
    }

    @GetMapping("/ai/estimate")
    public String page(@RequestParam(required = false) Long result, @RequestParam(required = false) String sample,
            @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        Long viewerId = principal == null ? null : principal.getId();
        EstimateView view = null;
        if (result != null) {
            view = queries.forSession(result, viewerId, AiSessionEstimates.ids(http.getSession(false)));
        } else if (sample != null) {
            view = queries.sample(viewerId);
        }
        return render(model, view, viewerId, http);
    }

    @GetMapping("/ai/estimate/{id:\\d+}")
    public String saved(@PathVariable long id, @AuthenticationPrincipal UserPrincipal principal, HttpServletRequest http, Model model) {
        return render(model, queries.forOwner(id, principal.getId()), principal.getId(), http);
    }

    private String render(Model model, EstimateView view, Long viewerId, HttpServletRequest http) {
        model.addAttribute("result", view);
        // 고정 예시는 사용자가 쓴 설명이 아니므로 폼에 채우지 않는다. 쓰던 설명은 ai-estimate.js가 되살린다.
        model.addAttribute("formInput", view == null || view.sample() ? "" : view.input());
        model.addAttribute("formPlatform", view == null || view.sample() ? null : view.platform());
        model.addAttribute("platforms", PLATFORMS);
        model.addAttribute("usage", estimates.usage(viewerId, http.getRemoteAddr()));
        model.addAttribute("limits", properties.ai().dailyLimit());
        return "ai/estimate";
    }
}
