package kr.ac.mjc.codemarket.user.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /**
     * 회원 행을 잠근다. 같은 의뢰인이 같은 판매자에게 "문의하기"를 동시에 눌러도 방이 하나만 생기게 줄을 세운다.
     * 요청 없는 방은 request_id가 null이라 MySQL 유일 키로 막을 수 없다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findWithLockById(Long id);
}
