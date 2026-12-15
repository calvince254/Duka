package duka.calpectechnologies.co.ke.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlatformSettingsRequest(
        @NotBlank(message = "Platform name is required")
        @Size(max = 120) String platformName,
        @Size(max = 200) String supportEmail,
        @Size(max = 50) String supportPhone,
        String paymentInstructions,
        boolean allowSelfRegistration,
        List<String> businessTypes
) {}
