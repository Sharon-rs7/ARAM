package com.aram.legalaid.controller;

import com.aram.legalaid.dto.AiChatRequest;
import com.aram.legalaid.service.AIClientService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Public unauthenticated chatbot endpoint for general grievance guidance.
 * Strictly strips any private complaint/conversation identifiers so guests
 * can only ask general informational questions.
 */
@RestController
@RequestMapping("/api/public/chat")
public class PublicChatController {

    private static final String EXPERIMENTAL_DISCLAIMER =
            "ARAM is an experimental grievance assistance and informational platform. " +
            "It is not a law firm, lawyer, government authority, or official complaint filing service. " +
            "Information and AI-generated content may contain errors. Users should verify important information through appropriate official channels.";

    private final AIClientService aiClientService;

    public PublicChatController(AIClientService aiClientService) {
        this.aiClientService = aiClientService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> askGuest(@RequestBody AiChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Message is required",
                    "message", "Please enter a question to get general grievance guidance."
            ));
        }

        String trimmed = request.message().trim();
        if (trimmed.length() > 1500) {
            trimmed = trimmed.substring(0, 1500);
        }

        String lang = (request.language() != null && !request.language().isBlank())
                ? request.language().trim()
                : "en";

        // Force GUEST role and null out all private case/conversation/citizen context fields
        AiChatRequest sanitized = new AiChatRequest(
                trimmed,
                lang,
                "GUEST",
                null,
                null,
                null,
                request.sessionId(),
                null
        );

        Map<String, Object> aiResponse = aiClientService.askChatbot(sanitized);
        Map<String, Object> result = new LinkedHashMap<>(aiResponse != null ? aiResponse : Map.of());
        result.put("guestMode", true);
        result.putIfAbsent("experimentalDisclaimer", EXPERIMENTAL_DISCLAIMER);
        return ResponseEntity.ok(result);
    }
}
