package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.service.AvatarStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Serves profile photos straight from the uploads folder. File names contain
 * random UUIDs, so they are unguessable; photos stay public so plain image
 * tags work in the web client and on the phone without auth headers.
 */
@RestController
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarStorageService avatarStorageService;

    @GetMapping("/api/avatars/{tenantId}/{userId}/{fileName:.+}")
    public ResponseEntity<Resource> servePhoto(@PathVariable Long tenantId,
                                               @PathVariable Long userId,
                                               @PathVariable String fileName) {
        Path file = avatarStorageService.resolveForServing(tenantId, userId, fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(new FileSystemResource(file));
    }
}
