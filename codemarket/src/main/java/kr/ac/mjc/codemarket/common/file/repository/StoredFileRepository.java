package kr.ac.mjc.codemarket.common.file.repository;

import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {
}
