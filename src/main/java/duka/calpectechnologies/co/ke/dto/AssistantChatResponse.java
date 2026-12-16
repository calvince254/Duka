package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssistantChatResponse {

    private String conversationId;
    private String reply;

    @Builder.Default
    private List<AssistantSuggestion> suggestions = new ArrayList<>();

    @Builder.Default
    private List<String> followUps = new ArrayList<>();

    private LocalDateTime lastActivityAt;
}
