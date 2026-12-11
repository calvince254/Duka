package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PlatformSettingsRequest;
import duka.calpectechnologies.co.ke.entity.PlatformSetting;
import duka.calpectechnologies.co.ke.repository.PlatformSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class PlatformSettingsService {

    private static final long SETTINGS_ID = 1L;

    private final PlatformSettingRepository platformSettingRepository;
    private final AuditLogService auditLogService;

    @Transactional
    public PlatformSetting getSettings() {
        return platformSettingRepository.findById(SETTINGS_ID)
                .orElseGet(() -> platformSettingRepository.save(
                        PlatformSetting.builder().id(SETTINGS_ID).build()));
    }

    @Transactional
    public PlatformSetting update(PlatformSettingsRequest request) {
        PlatformSetting settings = getSettings();
        Map<String, Object> before = Map.of(
                "platformName", String.valueOf(settings.getPlatformName()),
                "supportEmail", String.valueOf(settings.getSupportEmail()),
                "allowSelfRegistration", settings.isAllowSelfRegistration());
        settings.setPlatformName(request.platformName().trim());
        settings.setSupportEmail(trimToNull(request.supportEmail()));
        settings.setSupportPhone(trimToNull(request.supportPhone()));
        settings.setPaymentInstructions(trimToNull(request.paymentInstructions()));
        settings.setAllowSelfRegistration(request.allowSelfRegistration());
        PlatformSetting saved = platformSettingRepository.save(settings);
        auditLogService.recordPlatformAction("platform-settings", SETTINGS_ID, "UPDATE",
                "Platform settings updated", before,
                Map.of("platformName", String.valueOf(saved.getPlatformName()),
                        "supportEmail", String.valueOf(saved.getSupportEmail()),
                        "allowSelfRegistration", saved.isAllowSelfRegistration()));
        return saved;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
