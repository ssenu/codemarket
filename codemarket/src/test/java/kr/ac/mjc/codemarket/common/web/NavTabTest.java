package kr.ac.mjc.codemarket.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 좁은 화면 하단 탭 바에서 켜질 탭(스펙 2026-11-26-mobile-tabbar-design.md "켜지는 탭"). */
class NavTabTest {

    @Test
    void homeAndMarketPaths() {
        assertThat(NavTab.of("/", false)).isEqualTo(NavTab.HOME);
        assertThat(NavTab.of("/home", true)).isEqualTo(NavTab.HOME);
        assertThat(NavTab.of("/market", false)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/products/12", true)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/products/12/issues/3", true)).isEqualTo(NavTab.MARKET);
        assertThat(NavTab.of("/checkout/5", true)).isEqualTo(NavTab.MARKET);
    }

    @Test
    void outsourcingCoversContractsCreatorsAndAiWhenSignedIn() {
        assertThat(NavTab.of("/outsourcing", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/outsourcing/new", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/outsourcing/8", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/contracts/3", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/creators", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/creators/7", false)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/ai/estimate", true)).isEqualTo(NavTab.OUTSOURCING);
        assertThat(NavTab.of("/ai/estimate/4", true)).isEqualTo(NavTab.OUTSOURCING);
    }

    @Test
    void aiHasItsOwnTabBeforeSignIn() {
        assertThat(NavTab.of("/ai/estimate", false)).isEqualTo(NavTab.AI);
        assertThat(NavTab.of("/ai/estimate/4", false)).isEqualTo(NavTab.AI);
    }

    @Test
    void chatAndMe() {
        assertThat(NavTab.of("/chat", true)).isEqualTo(NavTab.CHAT);
        assertThat(NavTab.of("/chat/9", true)).isEqualTo(NavTab.CHAT);
        assertThat(NavTab.of("/me", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller/products/3/edit", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/seller/settlements", true)).isEqualTo(NavTab.ME);
        assertThat(NavTab.of("/admin", true)).isEqualTo(NavTab.ME);
    }

    /** 표에 없는 주소, 그리고 앞부분만 같은 주소(/marketing, /media, /chats)는 어느 탭도 켜지 않는다. */
    @Test
    void otherPathsLightNoTab() {
        for (String path : new String[] {"/notifications", "/policies/terms", "/error", "/login", "/join", "/files/3",
                "/marketing", "/media", "/chats", "/homepage", null}) {
            assertThat(NavTab.of(path, true)).as(String.valueOf(path)).isNull();
        }
    }
}
