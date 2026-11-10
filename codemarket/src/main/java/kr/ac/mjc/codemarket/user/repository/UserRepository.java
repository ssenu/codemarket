package kr.ac.mjc.codemarket.user.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByGoogleSub(String googleSub);

    /**
     * 회원 행을 잠근다. 같은 의뢰인이 같은 판매자에게 "문의하기"를 동시에 눌러도 방이 하나만 생기게 줄을 세운다.
     * 요청 없는 방은 request_id가 null이라 MySQL 유일 키로 막을 수 없다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findWithLockById(Long id);

    /**
     * 회원 행에 공유 잠금을 잡는다(FOR SHARE). 행을 가리키는 INSERT의 외래 키 검사가 잡을 공유 잠금을 미리 정한 순서로 잡아 둘 때 쓴다.
     * 다른 공유 잠금과는 함께 잡히고, 회원 행을 바꾸는 쪽(탈퇴)과는 줄을 선다.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<User> findWithShareLockById(Long id);
}
