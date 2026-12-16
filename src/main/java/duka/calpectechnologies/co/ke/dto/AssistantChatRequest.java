package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AssistantChatRequest {

    @Size(max = 60, message = "Conversation id is too long")
    private String conversationId;

    @NotBlank(message = "Type a message first")
    @Size(max = 2000, message = "Messages must be 2000 characters or fewer")
    private String message;

    // Support assistant only: what screen the user is on and any error they saw.
    @Size(max = 200, message = "Screen context is too long")
    private String screen;

    @Size(max = 300, message = "Path context is too long")
    private String path;

    @Size(max = 1000, message = "Error context is too long")
    private String error;

    // Public shopping assistant only: when set, answers stay limited to this shop.
    @Size(max = 120, message = "Shop context is too long")
    private String shopSlug;
}
