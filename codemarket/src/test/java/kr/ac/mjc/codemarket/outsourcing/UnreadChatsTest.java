package kr.ac.mjc.codemarket.outsourcing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import kr.ac.mjc.codemarket.outsourcing.repository.MessageRepository;
import kr.ac.mjc.codemarket.outsourcing.service.UnreadChats;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import kr.ac.mjc.codemarket.support.TestOutsourcing;
import kr.ac.mjc.codemarket.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * 상단 메뉴의 💬 수(스펙 7.7): 마지막으로 읽은 메시지 뒤에 상대나 시스템이 남긴 메시지가 있는 방의 수. 의뢰인으로 연 방과 제작자로 받은 방을 모두 센다.
 * 화면마다 도는 쿼리라, 메시지를 세지 않고 방마다 하나라도 있는지(EXISTS)만 본다.
 */
class UnreadChatsTest extends IntegrationTestBase {

    @Autowired
    private TestOutsourcing outsourcing;
    @Autowired
    private MessageRepository messages;
    @Autowired
    private UnreadChats unreadChats;

    private void say(long roomId, User as, String text) throws Exception {
        mvc.perform(post("/api/chat/rooms/" + roomId + "/messages").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("body", text)))).andExpect(status().isOk());
    }

    private void read(long roomId, User as) throws Exception {
        long last = messages.findMaxIdByRoomId(roomId).orElseThrow();
        mvc.perform(post("/api/chat/rooms/" + roomId + "/read").with(user(testUsers.principal(as))).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("lastMessageId", last)))).andExpect(status().isOk());
    }

    @Test
    void roomsWithAnUnreadMessageFromTheOtherSideOrTheSystemAreCountedOnBothSides() throws Exception {
        User minjun = testUsers.create("minjun@example.com", "김민준");
        User seoyeon = testUsers.createSeller("seoyeon@example.com", "이서연");
        User jihun = testUsers.createSeller("jihun@example.com", "박지훈");
        long request = outsourcing.requestRoom(minjun, seoyeon, "미용실 예약 앱");
        long inquiry = outsourcing.inquiryRoom(seoyeon, jihun);

        assertThat(messages.countSellerRoomsWithUnread(seoyeon.getId())).isEqualTo(1);
        assertThat(messages.countClientRoomsWithUnread(seoyeon.getId())).isZero();
        assertThat(unreadChats.rooms(minjun.getId())).isZero();

        say(inquiry, jihun, "문의 감사합니다");
        assertThat(messages.countClientRoomsWithUnread(seoyeon.getId())).isEqualTo(1);
        assertThat(unreadChats.rooms(seoyeon.getId())).isEqualTo(2);

        say(inquiry, seoyeon, "네, 반갑습니다");
        read(request, seoyeon);
        assertThat(unreadChats.rooms(seoyeon.getId())).isZero();
        assertThat(unreadChats.rooms(jihun.getId())).isEqualTo(1);
    }

    @Test
    void manyMessagesInOneRoomStillCountAsOneRoom() throws Exception {
        User minjun = testUsers.create("minjun@example.com", "김민준");
        User seoyeon = testUsers.createSeller("seoyeon@example.com", "이서연");
        long request = outsourcing.requestRoom(minjun, seoyeon, "미용실 예약 앱");
        for (int i = 0; i < 5; i++) {
            say(request, minjun, "메시지 " + i);
        }

        assertThat(unreadChats.rooms(seoyeon.getId())).isEqualTo(1);
        assertThat(unreadChats.rooms(minjun.getId())).isZero();
    }
}
