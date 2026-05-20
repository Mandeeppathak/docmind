package com.docmind.repository;

import com.docmind.model.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByUploadedBy(String username);
    Optional<Document> findByIdAndUploadedBy(Long id, String username);
}
