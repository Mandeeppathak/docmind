package com.docmind.controller;

import com.docmind.dto.AppDtos;
import com.docmind.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "General chat and RAG document Q&A")
@SecurityRequirement(name = "BearerAuth")
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    @Operation(summary = "General Gemini chat (no document context)",
               description = "Send any message to Gemini and get a response")
    public ResponseEntity<AppDtos.ChatResponse> generalChat(
            @Valid @RequestBody AppDtos.ChatRequest request) {
        return ResponseEntity.ok(chatService.generalChat(request.getMessage()));
    }

    @PostMapping("/ask/{documentId}")
    @Operation(summary = "Ask a question about a specific document (RAG)",
               description = "Retrieves relevant chunks and sends them as context to Gemini")
    public ResponseEntity<AppDtos.ChatResponse> askDocument(
            @PathVariable Long documentId,
            @Valid @RequestBody AppDtos.QuestionRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {
        AppDtos.ChatResponse response = chatService.askDocumentQuestion(
                documentId, request.getQuestion(), userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
}
