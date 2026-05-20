package com.docmind.repository;

import com.docmind.model.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface DocumentChunkRepository extends JpaRepository<DocumentChunk, Long> {

    List<DocumentChunk> findByDocumentId(Long documentId);

    void deleteByDocumentId(Long documentId);

    // Keyword search — searches chunk content for any of the given keywords
    @Query("SELECT c FROM DocumentChunk c WHERE c.document.id = :documentId " +
           "AND (" +
           "  LOWER(c.content) LIKE LOWER(CONCAT('%', :kw1, '%')) OR " +
           "  LOWER(c.content) LIKE LOWER(CONCAT('%', :kw2, '%')) OR " +
           "  LOWER(c.content) LIKE LOWER(CONCAT('%', :kw3, '%')) OR " +
           "  LOWER(c.content) LIKE LOWER(CONCAT('%', :kw4, '%')) OR " +
           "  LOWER(c.content) LIKE LOWER(CONCAT('%', :kw5, '%'))" +
           ") ORDER BY c.chunkIndex ASC")
    List<DocumentChunk> searchByKeywords(
            @Param("documentId") Long documentId,
            @Param("kw1") String kw1,
            @Param("kw2") String kw2,
            @Param("kw3") String kw3,
            @Param("kw4") String kw4,
            @Param("kw5") String kw5
    );

    // Fallback: return first N chunks if keyword search returns nothing
    List<DocumentChunk> findTop5ByDocumentIdOrderByChunkIndexAsc(Long documentId);
}
