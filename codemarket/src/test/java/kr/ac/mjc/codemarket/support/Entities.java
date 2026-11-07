package kr.ac.mjc.codemarket.support;

import java.time.LocalDateTime;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.test.util.ReflectionTestUtils;

/** DB 없이 도메인 규칙을 시험할 때 쓰는 도우미. */
public final class Entities {

    public static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 16, 10, 0);

    private Entities() {
    }

    public static <T extends BaseEntity> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, BaseEntity.class, "id", id, Long.class);
        return entity;
    }

    public static User user(long id) {
        return withId(User.register("user" + id + "@example.com", "hash", "회원" + id, NOW, false, NOW), id);
    }
}
