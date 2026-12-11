package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PlatformAnalyticsResponse;
import duka.calpectechnologies.co.ke.service.PlatformAnalyticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/platform")
@RequiredArgsConstructor
public class PlatformAnalyticsController {

    private final PlatformAnalyticsService platformAnalyticsService;

    @GetMapping("/analytics")
    @PreAuthorize("hasPermission(null, 'platform:analytics:view')")
    public ResponseEntity<PlatformAnalyticsResponse> analytics(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) List<Long> tenantId) {
        return ResponseEntity.ok(platformAnalyticsService.analytics(from, to, tenantId));
    }
}
