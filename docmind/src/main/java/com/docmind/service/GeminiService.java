package com.docmind.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.ExchangeStrategies;

import java.time.Duration;
import java.util.*;

@Service
@Slf4j
public class GeminiService {

    private final WebClient webClient;

    @Value("${app.gemini.api-key}")
    private String apiKey;

    @Value("${app.gemini.model}")
    private String model;

    @Value("${app.gemini.api-url}")
    private String apiUrl;

    public GeminiService() {
        ExchangeStrategies strategies = ExchangeStrategies.builder()
                .codecs(config -> config.defaultCodecs()
                        .maxInMemorySize(10 * 1024 * 1024))
                .build();

        this.webClient = WebClient.builder()
                .exchangeStrategies(strategies)
                .build();
    }

    /**
     * Send prompt using OpenAI-compatible API (works with OpenRouter, Groq, etc.)
     */
    public String ask(String prompt) {
        // Build OpenAI-format request body
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "user");
        message.put("content", prompt);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(message));
        body.put("max_tokens", 1024);
        body.put("temperature", 0.2);

        int maxRetries = 3;
        int delayMs = 10000; // 10 seconds

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                Map<?, ?> response = webClient.post()
                        .uri(apiUrl + "chat/completions")
                        .header("Authorization", "Bearer " + apiKey)
                        .header("HTTP-Referer", "http://localhost:8080")
                        .header("X-Title", "DocMind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(body)
                        .retrieve()
                        .bodyToMono(Map.class)
                        .timeout(Duration.ofSeconds(60))
                        .block();

                return extractText(response);

            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "";

                if ((msg.contains("429") || msg.contains("rate")) && attempt < maxRetries) {
                    log.warn("Rate limited. Waiting {}ms before retry {}/{}...", delayMs, attempt + 1, maxRetries);
                    try { Thread.sleep(delayMs); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                    delayMs *= 2;
                } else {
                    log.error("AI API call failed (attempt {}): {}", attempt, msg);
                    if (msg.contains("429")) {
                        throw new RuntimeException("Rate limit hit. Please wait a moment and try again.");
                    }
                    throw new RuntimeException("AI API error: " + msg);
                }
            }
        }
        throw new RuntimeException("AI API failed after " + maxRetries + " retries.");
    }

    @SuppressWarnings("unchecked")
    private String extractText(Map<?, ?> response) {
        if (response == null) return "No response received.";
        try {
            // OpenAI-compatible format: choices[0].message.content
            List<?> choices = (List<?>) response.get("choices");
            if (choices == null || choices.isEmpty()) {
                log.warn("Empty choices in response: {}", response);
                return "No answer generated.";
            }
            Map<?, ?> choice = (Map<?, ?>) choices.get(0);
            Map<?, ?> msg = (Map<?, ?>) choice.get("message");
            return (String) msg.get("content");
        } catch (Exception e) {
            log.error("Failed to parse AI response: {}", response, e);
            return "Failed to parse response.";
        }
    }
}
