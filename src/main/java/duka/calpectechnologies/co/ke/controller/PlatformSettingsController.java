package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PlatformSettingsRequest;
import duka.calpectechnologies.co.ke.dto.PlatformSettingsResponse;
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
    public ResponseEntity<PlatformSettingsResponse> getSettings() {
        return ResponseEntity.ok(PlatformSettingsResponse.from(platformSettingsService.getSettings()));
    }

    @PutMapping
    @PreAuthorize("hasPermission(null, 'platform:settings:edit')")
    public ResponseEntity<PlatformSettingsResponse> update(
            @Valid @RequestBody PlatformSettingsRequest request) {
        return ResponseEntity.ok(PlatformSettingsResponse.from(platformSettingsService.update(request)));
    }
}
