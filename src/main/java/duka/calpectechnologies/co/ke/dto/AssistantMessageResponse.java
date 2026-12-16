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
public class AssistantMessageResponse {

    private Long id;
    // USER or ASSISTANT
    private String role;
    private String content;

    @Builder.Default
    private List<AssistantSuggestion> suggestions = new ArrayList<>();

    private LocalDateTime createdAt;
}
