package kr.ac.mjc.codemarket.creator.repository;

import java.util.List;
import kr.ac.mjc.codemarket.user.model.SellerProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 제작자 목록(O05)의 판매자 조회. 핵심 테이블이라 읽기만 한다. 탈퇴한 회원(WITHDRAWN)은 빠진다. */
public interface CreatorRepository extends Repository<SellerProfile, Long> {

    /**
     * q는 닉네임이나 소개 한 줄(headline)에 들어 있는 말이다. LIKE 특수문자는 '!'로 이스케이프한 값을 넘긴다.
     * q, tech가 null이면 그 조건을 쓰지 않는다. 최근 등록한 판매자부터.
     */
    @Query(value = """
            select sp from SellerProfile sp join fetch sp.user u
            where u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and (:q is null or lower(u.nickname) like lower(concat('%', :q, '%')) escape '!'
                   or lower(sp.headline) like lower(concat('%', :q, '%')) escape '!')
              and (:tech is null or :tech member of sp.techStack)
              and (:available = false or sp.outsourcingAvailable = true)
            order by sp.id desc
            """, countQuery = """
            select count(sp) from SellerProfile sp join sp.user u
            where u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
              and (:q is null or lower(u.nickname) like lower(concat('%', :q, '%')) escape '!'
                   or lower(sp.headline) like lower(concat('%', :q, '%')) escape '!')
              and (:tech is null or :tech member of sp.techStack)
              and (:available = false or sp.outsourcingAvailable = true)
            """)
    Page<SellerProfile> search(@Param("q") String q, @Param("tech") String tech, @Param("available") boolean available,
            Pageable pageable);

    /** 검색에 고를 수 있는 기술 스택. 활동 중인 판매자가 쓴 값만. */
    @Query("""
            select distinct t from SellerProfile sp join sp.user u join sp.techStack t
            where u.status = kr.ac.mjc.codemarket.user.model.UserStatus.ACTIVE
            order by t
            """)
    List<String> findTechOptions();
}
