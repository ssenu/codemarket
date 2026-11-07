package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.ChatRoom;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
}
