package kr.ac.mjc.codemarket.admin.repository;

import kr.ac.mjc.codemarket.user.model.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** 관리자 화면의 회원 조회. 읽기만 한다. */
public interface AdminUserRepository extends Repository<User, Long> {

    @Query("select count(u) from User u")
    long countAll();

    /** 최근 가입한 회원부터. */
    @Query(value = "select u from User u order by u.id desc", countQuery = "select count(u) from User u")
    Page<User> findPage(Pageable pageable);
}
