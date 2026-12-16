package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A link card the storefront can render under an assistant reply.
 * type = "product" or "shop".
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssistantSuggestion {

    private String type;
    private String title;
    private String subtitle;
    // Shop slug (storeCode/token) used in storefront URLs.
    private String slug;
    // URL-safe product name segment for product links.
    private String productName;
    private String meta;
}
