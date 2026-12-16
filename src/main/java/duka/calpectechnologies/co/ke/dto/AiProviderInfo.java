package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** What the admin console needs to render provider-specific hints. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiProviderInfo {

    private String key;
    private String label;
    private String defaultBaseUrl;
    private String defaultModel;
    private String keyPlaceholder;
    private String notes;
    private boolean baseUrlRequired;
    private boolean baseUrlOptional;
}
