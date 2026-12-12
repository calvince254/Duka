package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ProfileResponse;
import duka.calpectechnologies.co.ke.dto.UpdateProfileRequest;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * Lets a signed-in user view and update their own name, phone and photo.
 * Email is deliberately not editable here.
 */
@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final String PHONE_PATTERN = "^\\+?[0-9()\\-\\s]{7,30}$";

    private final UserRepository userRepository;
    private final AvatarStorageService avatarStorageService;
    private final AuditLogService auditLogService;
    private final TenantRepository tenantRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final StoreTokenService storeTokenService;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Long userId, Long tenantId) {
        return toResponse(requireUser(userId, tenantId));
    }

    @Transactional
    public ProfileResponse updateProfile(Long userId, Long tenantId, UpdateProfileRequest request) {
        User user = requireUser(userId, tenantId);
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isEmpty()) {
            throw new BadRequestException("Name is required");
        }
        String phone = normalizePhone(request.getPhone());

        Map<String, Object> before = new HashMap<>();
        before.put("name", user.getName());
        before.put("phone", user.getPhone());

        user.setName(name);
        user.setPhone(phone);
        userRepository.save(user);

        Map<String, Object> after = new HashMap<>();
        after.put("name", user.getName());
        after.put("phone", user.getPhone());
        auditLogService.recordTenantAction("user", userId, "UPDATE",
                "Profile details updated", before, after);

        return toResponse(user);
    }

    @Transactional
    public ProfileResponse updateAvatar(Long userId, Long tenantId, MultipartFile file) {
        User user = requireUser(userId, tenantId);
        String previousPath = user.getAvatarPath();
        String newPath = avatarStorageService.store(tenantId, userId, file);

        user.setAvatarPath(newPath);
        userRepository.save(user);
        avatarStorageService.deleteQuietly(previousPath);

        auditLogService.recordTenantAction("user", userId, "UPDATE",
                "Profile photo updated", null, Map.of("avatar", "updated"));

        return toResponse(user);
    }

    private User requireUser(Long userId, Long tenantId) {
        return userRepository.findByIdAndTenantId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private ProfileResponse toResponse(User user) {
        Tenant tenant = tenantRepository.findById(user.getTenantId()).orElse(null);
        String businessName = tenantSettingsRepository.findByTenantId(user.getTenantId())
                .map(settings -> settings.getBusinessName())
                .filter(name -> name != null && !name.isBlank())
                .orElseGet(() -> tenant == null ? null : tenant.getName());
        return ProfileResponse.builder()
                .id(user.getId())
                .tenantId(user.getTenantId())
                .name(user.getName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(avatarStorageService.publicUrl(
                        user.getTenantId(), user.getId(), user.getAvatarPath()))
                .businessName(businessName)
                .storeSlug(tenant == null ? null : storeCode(tenant))
                .build();
    }

    private String storeCode(Tenant tenant) {
        return tenant.getStoreCode() != null && !tenant.getStoreCode().isBlank()
                ? tenant.getStoreCode()
                : storeTokenService.create(tenant.getId());
    }

    private String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String phone = raw.trim();
        if (!phone.matches(PHONE_PATTERN)) {
            throw new BadRequestException("Enter a valid phone number");
        }
        return phone;
    }
}
