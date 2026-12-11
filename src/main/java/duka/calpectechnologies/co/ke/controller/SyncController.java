package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.security.JwtTokenProvider;
import duka.calpectechnologies.co.ke.service.SyncService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/sync")
public class SyncController {
    
    private final SyncService syncService;
    private final JwtTokenProvider jwtTokenProvider;
    
    public SyncController(SyncService syncService, JwtTokenProvider jwtTokenProvider) {
        this.syncService = syncService;
        this.jwtTokenProvider = jwtTokenProvider;
    }
    
    /**
     * Validate stock availability for real-time multi-seller mode.
     * Mobile app calls this before allowing a sale to proceed.
     */
    @PostMapping("/validate-stock")
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<StockValidationResponse> validateStock(@Valid @RequestBody StockValidationRequest request) {
        return ResponseEntity.ok(syncService.validateStock(request));
    }
    
    /**
     * Full sync endpoint for mobile devices.
     * Accepts offline sales and returns updated products.
     */
    @PostMapping
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<SyncResponse> sync(
            @Valid @RequestBody SyncRequest request,
            @RequestHeader("Authorization") String authHeader) {
        Long userId = extractUserId(authHeader);
        return ResponseEntity.ok(syncService.sync(request, userId));
    }
    
    private Long extractUserId(String authHeader) {
        String token = authHeader.substring(7);
        return jwtTokenProvider.getUserIdFromToken(token);
    }
}
