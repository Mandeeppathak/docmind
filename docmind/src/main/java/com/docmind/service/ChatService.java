package com.docmind.service;

import com.docmind.dto.AppDtos;
import com.docmind.model.DocumentChunk;
import com.docmind.repository.DocumentChunkRepository;
import com.docmind.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {

    private final GeminiService geminiService;
    private final DocumentChunkRepository chunkRepository;
    private final DocumentRepository documentRepository;

    @Value("${app.gemini.model}")
    private String model;

    // Stop words to ignore during keyword extraction
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "is", "it", "in", "on", "at", "to", "for",
            "of", "and", "or", "but", "not", "with", "this", "that", "are",
            "was", "were", "be", "been", "being", "have", "has", "had",
            "do", "does", "did", "will", "would", "can", "could", "should",
            "may", "might", "what", "how", "why", "when", "where", "who",
            "which", "their", "there", "from", "by", "as", "into", "about",
            "than", "so", "if", "then", "its", "my", "your", "our", "we",
            "i", "me", "you", "he", "she", "they", "us", "him", "her"
    );

    /**
     * General chat with Gemini (no document context).
     */
    public AppDtos.ChatResponse generalChat(String message) {
        String answer = geminiService.ask(message);
        return new AppDtos.ChatResponse(answer, model);
    }

    /**
     * RAG: retrieve relevant chunks, augment prompt, generate answer.
     */
    public AppDtos.ChatResponse askDocumentQuestion(Long documentId, String question, String username) {
        // Verify document belongs to user
        documentRepository.findByIdAndUploadedBy(documentId, username)
                .orElseThrow(() -> new RuntimeException(
                        "Document not found or you don't have access to it."));

        // Extract keywords from question
        List<String> keywords = extractKeywords(question);
        log.info("Keywords extracted: {}", keywords);

        // Pad keywords list to exactly 5 (required by repository @Query)
        while (keywords.size() < 5) keywords.add(UUID.randomUUID().toString()); // dummy to not match
        String kw1 = keywords.get(0), kw2 = keywords.get(1),
               kw3 = keywords.get(2), kw4 = keywords.get(3), kw5 = keywords.get(4);

        // Search for relevant chunks
        List<DocumentChunk> relevantChunks = chunkRepository.searchByKeywords(
                documentId, kw1, kw2, kw3, kw4, kw5);

        // Fallback: if no chunks matched, use the first 5 chunks
        if (relevantChunks.isEmpty()) {
            log.warn("No keyword matches found for doc {}. Using first 5 chunks as fallback.", documentId);
            relevantChunks = chunkRepository.findTop5ByDocumentIdOrderByChunkIndexAsc(documentId);
        }

        // Take top 5 chunks (already ordered by chunk_index)
        List<DocumentChunk> topChunks = relevantChunks.stream().limit(5).toList();

        // Build context string
        String context = topChunks.stream()
                .map(c -> "--- Chunk " + c.getChunkIndex() + " ---\n" + c.getContent())
                .collect(Collectors.joining("\n\n"));

        // Build RAG prompt
        String prompt = buildRagPrompt(context, question);

        String answer = geminiService.ask(prompt);
        return new AppDtos.ChatResponse(answer, model);
    }

    // ---- Helpers ----

    private List<String> extractKeywords(String question) {
        return Arrays.stream(question.toLowerCase().split("[^a-zA-Z0-9]+"))
                .filter(word -> word.length() > 2)
                .filter(word -> !STOP_WORDS.contains(word))
                .distinct()
                .limit(5)
                .collect(Collectors.toList());
    }

    private String buildRagPrompt(String context, String question) {
        return """
                You are a document assistant. Answer the user's question using ONLY the context below.
                If the answer is not in the context, say: "I could not find this information in the document."
                Do NOT make up information. Be concise and accurate.

                CONTEXT:
                %s

                QUESTION: %s

                ANSWER:""".formatted(context, question);
    }
}
