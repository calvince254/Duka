package duka.calpectechnologies.co.ke.dto;

import duka.calpectechnologies.co.ke.entity.PlatformSetting;
import duka.calpectechnologies.co.ke.util.BusinessTypes;

import java.time.LocalDateTime;
import java.util.List;

public record PlatformSettingsResponse(
        Long id,
        String platformName,
        String supportEmail,
        String supportPhone,
        String paymentInstructions,
        boolean allowSelfRegistration,
        List<String> businessTypes,
        List<String> builtInTypes,
        LocalDateTime updatedAt
) {

    public static PlatformSettingsResponse from(PlatformSetting settings) {
        return new PlatformSettingsResponse(
                settings.getId(),
                settings.getPlatformName(),
                settings.getSupportEmail(),
                settings.getSupportPhone(),
                settings.getPaymentInstructions(),
                settings.isAllowSelfRegistration(),
                BusinessTypes.read(settings.getCustomBusinessTypes()),
                BusinessTypes.CATALOG,
                settings.getUpdatedAt());
    }
}
