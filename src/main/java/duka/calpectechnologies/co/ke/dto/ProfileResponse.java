package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileResponse {

    private Long id;
    private Long tenantId;
    private String name;
    private String email;
    private String phone;
    private String avatarUrl;
    private String businessName;
    // Public store handle used in /store/{storeSlug}.
    private String storeSlug;
}
