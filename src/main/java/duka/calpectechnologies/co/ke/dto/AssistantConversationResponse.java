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
public class AssistantConversationResponse {

    private String conversationId;
    private String scope;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime lastActivityAt;

    @Builder.Default
    private List<AssistantMessageResponse> messages = new ArrayList<>();
}
