package kr.ac.mjc.codemarket.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import kr.ac.mjc.codemarket.notification.model.NotificationType;
import kr.ac.mjc.codemarket.notification.service.NotificationService;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 🔔 알림 목록(스펙 7.7): 본인 알림만 새것부터, 눌러서 읽기와 모두 읽음, 모든 화면의 상단 메뉴에 안 읽은 알림 수와 💬 표시. */
class NotificationPageTest extends IntegrationTestBase {

    @Autowired
    private NotificationService notifications;
    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private JdbcTemplate jdbc;

    private User client;
    private User seller;

    @BeforeEach
    void setUp() {
        client = testUsers.create("client@example.com", "김민준");
        seller = testUsers.createSeller("seller@example.com", "이서연");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private long idOf(String message) {
        return jdbc.queryForObject("select id from notification where message = ?", Long.class, message);
    }

    @Test
    void theListShowsMyNotificationsNewestFirst() throws Exception {
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "이서연님이 견적을 보냈습니다.", "/chat/1");
        clock.advance(Duration.ofHours(3));
        notifications.notify(client.getId(), NotificationType.DELIVERY_SUBMITTED, "이서연님이 '설계' 단계를 납품했습니다.", "/contracts/1");
        clock.advance(Duration.ofMinutes(30));
        notifications.notify(client.getId(), NotificationType.ISSUE_COMMENTED, "새 댓글이 달렸습니다.", "/products/1/issues/1");
        notifications.notify(seller.getId(), NotificationType.ORDER_RECEIVED, "판매자에게만 가는 알림", "/seller/products");

        String html = page(get("/notifications").with(user(testUsers.principal(client))));

        assertThat(html).contains("/css/notifications.css", "/js/notifications.js", "data-read-all", "#i-bug", "#i-box", "#i-clipboard",
                        "href=\"/contracts/1\"", "방금 전", "30분 전", "3시간 전")
                .doesNotContain("판매자에게만 가는 알림");
        assertThat(html.indexOf("새 댓글이 달렸습니다.")).isLessThan(html.indexOf("단계를 납품했습니다."));
        assertThat(html.indexOf("단계를 납품했습니다.")).isLessThan(html.indexOf("견적을 보냈습니다."));
        assertThat(html.split("class=\"notification-dot\"", -1)).hasSize(4);
    }

    @Test
    void openingANotificationMarksItReadAndOnlyTheOwnerCan() throws Exception {
        notifications.notify(client.getId(), NotificationType.CONTRACT_PAID, "계약이 시작되었습니다.", "/contracts/7");
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적이 왔습니다.", "/chat/3");
        long id = idOf("계약이 시작되었습니다.");

        mvc.perform(post("/api/notifications/" + id + "/read").with(user(testUsers.principal(seller))).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/notifications/" + id + "/read").with(user(testUsers.principal(client))).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.link").value("/contracts/7"));
        assertThat(notifications.unreadCount(client.getId())).isEqualTo(1);

        mvc.perform(post("/api/notifications/read-all").with(user(testUsers.principal(client))).with(csrf())).andExpect(status().isOk());
        assertThat(notifications.unreadCount(client.getId())).isZero();
        assertThat(page(get("/notifications").with(user(testUsers.principal(client))))).doesNotContain("data-read-all", "notification-dot");
        mvc.perform(post("/api/notifications/read-all").with(csrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void everyPageHeaderShowsUnreadNotificationsAndUnreadChats() throws Exception {
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적 1", "/chat/1");
        notifications.notify(client.getId(), NotificationType.QUOTE_RECEIVED, "견적 2", "/chat/1");
        long roomId = outsourcing.inquiryRoom(client, seller);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(seller))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", "안녕하세요")))).andExpect(status().isOk());

        assertThat(page(get("/market").with(user(testUsers.principal(client)))))
                .contains("href=\"/notifications\"", "aria-label=\"알림, 안 읽은 알림 2개\"", "aria-label=\"채팅, 안 읽은 대화 1개\"",
                        "class=\"dot\"");

        notifications.markAllRead(client.getId());
        long last = jdbc.queryForObject("select max(id) from message where room_id = ?", Long.class, roomId);
        mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(client))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", last)))).andExpect(status().isOk());

        assertThat(page(get("/market").with(user(testUsers.principal(client)))))
                .contains("aria-label=\"알림\"", "aria-label=\"채팅\"").doesNotContain("class=\"dot\"", "안 읽은 알림");
        assertThat(page(get("/market"))).doesNotContain("href=\"/notifications\"");
    }

    @Test
    void anEmptyListSaysSoAndVisitorsMustLogIn() throws Exception {
        assertThat(page(get("/notifications").with(user(testUsers.principal(client))))).contains("아직 알림이 없습니다.");
        mvc.perform(get("/notifications")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/login"));
    }
}
