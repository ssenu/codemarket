package kr.ac.mjc.codemarket.outsourcing.repository;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    List<Delivery> findByMilestoneIdOrderByIdAsc(Long milestoneId);

    /** 계약 화면의 납품 기록: 이 계약의 모든 납품을 오래된 것부터. */
    List<Delivery> findByMilestoneContractIdOrderByIdAsc(Long contractId);

    /** 이 파일이 userId가 당사자인 계약의 납품물인지. 납품 파일 다운로드 권한(스펙 10장)에 쓴다. */
    @Query("""
            select count(d) > 0 from Delivery d
            where d.file.id = :fileId and (d.milestone.contract.client.id = :userId or d.milestone.contract.seller.id = :userId)
            """)
    boolean existsFileForParty(@Param("fileId") Long fileId, @Param("userId") Long userId);
}
