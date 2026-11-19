package kr.ac.mjc.codemarket.review.repository;

import java.util.Optional;
import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 핵심 테이블(users)을 읽기만 하는 Repository. 리뷰 작성자를 연결할 때만 쓴다. */
public interface ReviewAuthorRepository extends Repository<User, Long> {

    @Query("select u from User u where u.id = :id")
    Optional<User> findUser(@Param("id") long id);

    /** dev 샘플 리뷰(DevReviewLoader)가 샘플 계정을 찾을 때만 쓴다. */
    @Query("select u from User u where u.email = :email")
    Optional<User> findByEmail(@Param("email") String email);
}
