package duka.calpectechnologies.co.ke.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ValidateTokenResponse {

    private Boolean valid;
    private String subscriptionStatus;
    private String gracePeriodToken;
    private Long gracePeriodExpiresAt;
    private String message;
}
