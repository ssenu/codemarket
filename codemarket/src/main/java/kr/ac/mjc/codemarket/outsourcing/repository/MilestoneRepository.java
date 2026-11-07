package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.Milestone;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MilestoneRepository extends JpaRepository<Milestone, Long> {
}
