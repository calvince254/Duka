package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiConfigResponse {

    private Long id;
    private String name;
    private String provider;
    private String providerLabel;
    private String baseUrl;
    private String effectiveBaseUrl;
    private String model;
    private boolean hasApiKey;
    private String apiKeyHint;
    private String extraJson;
    private boolean active;
    private String lastTestStatus;
    private String lastTestMessage;
    private LocalDateTime lastTestAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
