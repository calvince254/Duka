package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.SellingModeResponse;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/selling-mode")
@RequiredArgsConstructor
public class SellingModeController {

    private final UserRepository userRepository;
    private final TenantSettingsRepository tenantSettingsRepository;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<SellingModeResponse> current(Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long userId = (Long) authentication.getPrincipal();
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        String syncMode = tenantSettingsRepository.findByTenantId(tenantId)
                .map(settings -> settings.getSyncMode().name())
                .orElse(TenantSettings.SyncMode.SINGLE_SELLER.name());
        return ResponseEntity.ok(new SellingModeResponse(
                userId,
                Boolean.TRUE.equals(user.getCanSell()),
                userRepository.countSellersByTenantId(tenantId),
                syncMode));
    }
}
