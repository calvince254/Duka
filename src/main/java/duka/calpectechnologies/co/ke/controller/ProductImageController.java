package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.service.ProductImageService;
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
 * Serves product photos straight from the uploads folder. File names are random
 * UUIDs, so the URLs are unguessable; photos are public so plain img tags work
 * in the web client and on the phone without auth headers.
 */
@RestController
@RequiredArgsConstructor
public class ProductImageController {

    private final ProductImageService productImageService;

    @GetMapping("/api/product-images/{tenantId}/{productId}/{fileName:.+}")
    public ResponseEntity<Resource> servePhoto(@PathVariable Long tenantId,
                                               @PathVariable Long productId,
                                               @PathVariable String fileName) {
        Path file = productImageService.resolveForServing(tenantId, productId, fileName);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(new FileSystemResource(file));
    }
}
