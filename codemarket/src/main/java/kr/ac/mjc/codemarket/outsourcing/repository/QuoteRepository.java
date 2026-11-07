package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import java.util.Optional;
import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    /** 새 견적을 보내면 이 방의 검토 중(SENT) 견적은 SUPERSEDED가 된다. */
    List<Quote> findByRoomIdAndStatus(Long roomId, QuoteStatus status);

    /** 견적의 방 id만 읽는다. 방을 잠근 뒤에 견적을 읽기 위해서다(엔티티를 먼저 읽으면 잠금 전의 값이 남는다). */
    @Query("select q.room.id from Quote q where q.id = :id")
    Optional<Long> findRoomIdById(@Param("id") Long id);
}
