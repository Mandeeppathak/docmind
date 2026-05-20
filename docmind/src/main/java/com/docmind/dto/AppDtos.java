package com.docmind.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

public class AppDtos {

    // ---- Chat ----

    @Data
    @NoArgsConstructor
    public static class ChatRequest {
        @NotBlank(message = "Message cannot be empty")
        private String message;
    }

    @Data
    @NoArgsConstructor
    public static class QuestionRequest {
        @NotBlank(message = "Question cannot be empty")
        private String question;
    }

    @Data
    @AllArgsConstructor
    public static class ChatResponse {
        private String answer;
        private String model;
    }

    // ---- Document ----

    @Data
    @AllArgsConstructor
    public static class UploadResponse {
        private Long documentId;
        private String fileName;
        private int totalChunks;
        private String message;
    }

    @Data
    @AllArgsConstructor
    public static class DocumentInfo {
        private Long id;
        private String fileName;
        private String uploadedBy;
        private LocalDateTime uploadedAt;
        private Integer totalChunks;
    }
}
