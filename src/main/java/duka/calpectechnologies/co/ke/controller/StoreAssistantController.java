package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.AssistantChatRequest;
import duka.calpectechnologies.co.ke.dto.AssistantChatResponse;
import duka.calpectechnologies.co.ke.dto.AssistantConversationResponse;
import duka.calpectechnologies.co.ke.service.PublicAssistantService;
import duka.calpectechnologies.co.ke.util.ClientIps;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public shopping assistant for the Find a Shop / Find a Product pages. */
@RestController
@RequestMapping("/api/store/assistant")
@RequiredArgsConstructor
public class StoreAssistantController {

    private final PublicAssistantService publicAssistantService;

    @PostMapping("/chat")
    public ResponseEntity<AssistantChatResponse> chat(
            HttpServletRequest httpRequest,
            @Valid @RequestBody AssistantChatRequest request) {
        return ResponseEntity.ok(publicAssistantService.chat(ClientIps.resolve(httpRequest), request));
    }

    @GetMapping("/conversations/{publicId}")
    public ResponseEntity<AssistantConversationResponse> conversation(@PathVariable String publicId) {
        return ResponseEntity.ok(publicAssistantService.conversation(publicId));
    }

    @PostMapping("/conversations/{publicId}/close")
    public ResponseEntity<Void> close(@PathVariable String publicId) {
        publicAssistantService.closeConversation(publicId);
        return ResponseEntity.noContent().build();
    }
}
