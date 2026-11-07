package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Message;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByRoomIdAndIdGreaterThanOrderByIdAsc(Long roomId, Long afterId);
}
