package kr.ac.mjc.codemarket.outsourcing.repository;

import kr.ac.mjc.codemarket.outsourcing.model.Quote;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuoteRepository extends JpaRepository<Quote, Long> {
}
