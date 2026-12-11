package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.ProfileResponse;
import duka.calpectechnologies.co.ke.dto.UpdateProfileRequest;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @GetMapping
    public ProfileResponse getProfile(Authentication authentication) {
        return profileService.getProfile(userId(authentication), TenantContext.getCurrentTenant());
    }

    @PutMapping
    public ProfileResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request,
                                         Authentication authentication) {
        return profileService.updateProfile(
                userId(authentication), TenantContext.getCurrentTenant(), request);
    }

    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileResponse updateAvatar(@RequestParam("file") MultipartFile file,
                                        Authentication authentication) {
        return profileService.updateAvatar(
                userId(authentication), TenantContext.getCurrentTenant(), file);
    }

    private Long userId(Authentication authentication) {
        return (Long) authentication.getPrincipal();
    }
}
