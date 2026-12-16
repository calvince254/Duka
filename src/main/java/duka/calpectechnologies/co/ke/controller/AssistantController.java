package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.AssistantChatRequest;
import duka.calpectechnologies.co.ke.dto.AssistantChatResponse;
import duka.calpectechnologies.co.ke.dto.AssistantConversationResponse;
import duka.calpectechnologies.co.ke.service.SupportAssistantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Signed-in, permission-scoped support assistant. */
@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {

    private final SupportAssistantService supportAssistantService;

    @PostMapping("/chat")
    public ResponseEntity<AssistantChatResponse> chat(
            Authentication authentication,
            @Valid @RequestBody AssistantChatRequest request) {
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(supportAssistantService.chat(userId, request));
    }

    @GetMapping("/conversations/active")
    public ResponseEntity<AssistantConversationResponse> active(Authentication authentication) {
        Long userId = (Long) authentication.getPrincipal();
        AssistantConversationResponse response = supportAssistantService.activeConversation(userId);
        return response == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(response);
    }

    @PostMapping("/conversations/{publicId}/close")
    public ResponseEntity<Void> close(
            Authentication authentication,
            @PathVariable String publicId) {
        Long userId = (Long) authentication.getPrincipal();
        supportAssistantService.closeConversation(userId, publicId);
        return ResponseEntity.noContent().build();
    }
}
