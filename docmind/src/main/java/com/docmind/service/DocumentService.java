package com.docmind.service;

import com.docmind.dto.AppDtos;
import com.docmind.model.Document;
import com.docmind.model.DocumentChunk;
import com.docmind.repository.DocumentChunkRepository;
import com.docmind.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;

    @Value("${app.upload.dir}")
    private String uploadDir;

    private static final int CHUNK_SIZE = 300;   // words per chunk
    private static final int OVERLAP = 50;        // words overlap between chunks

    @Transactional
    public AppDtos.UploadResponse uploadDocument(MultipartFile file, String username) {
        // Validate file type
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || !originalFilename.toLowerCase().endsWith(".pdf")) {
            throw new IllegalArgumentException("Only PDF files are supported.");
        }

        // Convert relative path to an absolute path to prevent Windows/Tomcat target directory errors
        Path uploadPath = Paths.get(uploadDir).toAbsolutePath().normalize();
        if (!Files.exists(uploadPath)) {
            try {
                Files.createDirectories(uploadPath);
            } catch (IOException e) {
                throw new RuntimeException("Could not create uploads directory.", e);
            }
        }

        String savedFileName = System.currentTimeMillis() + "_" + originalFilename;
        Path filePath = uploadPath.resolve(savedFileName);

        // Fixed saving mechanism: explicitly copying the input stream using absolute NIO Path mapping
        try {
            Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save PDF file.", e);
        }

        // Parse PDF and extract text
        String fullText = extractTextFromPdf(filePath.toFile());
        if (fullText == null || fullText.isBlank()) {
            throw new RuntimeException("Could not extract text from PDF. The file may be scanned/image-only.");
        }

        // Save document metadata
        Document document = Document.builder()
                .fileName(originalFilename)
                .filePath(filePath.toString())
                .uploadedBy(username)
                .build();
        document = documentRepository.save(document);

        // Chunk the text and save
        List<String> chunks = chunkText(fullText);
        List<DocumentChunk> chunkEntities = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = DocumentChunk.builder()
                    .document(document)
                    .content(chunks.get(i))
                    .chunkIndex(i)
                    .pageNumber(0) // simplified; per-page tracking not needed for RAG
                    .build();
            chunkEntities.add(chunk);
        }
        chunkRepository.saveAll(chunkEntities);

        // Update total chunks count
        document.setTotalChunks(chunks.size());
        documentRepository.save(document);

        log.info("Uploaded document '{}' — {} chunks for user '{}'",
                originalFilename, chunks.size(), username);

        return new AppDtos.UploadResponse(
                document.getId(),
                originalFilename,
                chunks.size(),
                "Document uploaded and processed successfully."
        );
    }

    public List<AppDtos.DocumentInfo> getUserDocuments(String username) {
        return documentRepository.findByUploadedBy(username).stream()
                .map(d -> new AppDtos.DocumentInfo(
                        d.getId(), d.getFileName(),
                        d.getUploadedBy(), d.getUploadedAt(), d.getTotalChunks()))
                .toList();
    }

    @Transactional
    public void deleteDocument(Long documentId, String username) {
        Document document = documentRepository.findByIdAndUploadedBy(documentId, username)
                .orElseThrow(() -> new RuntimeException("Document not found or access denied."));

        // Delete file from disk
        try {
            Files.deleteIfExists(Paths.get(document.getFilePath()));
        } catch (IOException e) {
            log.warn("Could not delete file: {}", document.getFilePath());
        }

        chunkRepository.deleteByDocumentId(documentId);
        documentRepository.delete(document);
    }

    // ---- Helpers ----

    private String extractTextFromPdf(File pdfFile) {
        try (PDDocument pdDoc = org.apache.pdfbox.Loader.loadPDF(pdfFile)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(pdDoc);
        } catch (IOException e) {
            log.error("PDFBox extraction failed: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * Split text into overlapping word chunks.
     * CHUNK_SIZE = 300 words, OVERLAP = 50 words.
     */
    private List<String> chunkText(String text) {
        String[] words = text.split("\\s+");
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < words.length) {
            int end = Math.min(start + CHUNK_SIZE, words.length);
            String chunk = String.join(" ", Arrays.copyOfRange(words, start, end));
            chunks.add(chunk.trim());
            if (end == words.length) break;
            start += (CHUNK_SIZE - OVERLAP);
        }
        return chunks;
    }
}