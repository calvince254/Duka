package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.entity.AuditLog;
import duka.calpectechnologies.co.ke.service.AuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/platform/audit-logs")
@RequiredArgsConstructor
public class PlatformAuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'platform:audit:view')")
    public ResponseEntity<Page<AuditLog>> list(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(auditLogService.search(
                tenantId, entityType, action, from, to, pageable));
    }
}
