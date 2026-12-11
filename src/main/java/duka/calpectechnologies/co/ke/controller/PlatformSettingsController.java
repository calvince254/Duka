package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PlatformSettingsRequest;
import duka.calpectechnologies.co.ke.entity.PlatformSetting;
import duka.calpectechnologies.co.ke.service.PlatformSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/platform/settings")
@RequiredArgsConstructor
public class PlatformSettingsController {

    private final PlatformSettingsService platformSettingsService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'platform:settings:view')")
    public ResponseEntity<PlatformSetting> getSettings() {
        return ResponseEntity.ok(platformSettingsService.getSettings());
    }

    @PutMapping
    @PreAuthorize("hasPermission(null, 'platform:settings:edit')")
    public ResponseEntity<PlatformSetting> update(@Valid @RequestBody PlatformSettingsRequest request) {
        return ResponseEntity.ok(platformSettingsService.update(request));
    }
}
