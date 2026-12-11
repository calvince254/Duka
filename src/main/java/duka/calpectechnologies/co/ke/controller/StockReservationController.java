package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.CartReservationRequest;
import duka.calpectechnologies.co.ke.entity.StockReservation;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.StockReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stock-reservations")
@RequiredArgsConstructor
public class StockReservationController {

    private final StockReservationService reservationService;

    @PutMapping
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<List<StockReservation>> replaceCart(
            @Valid @RequestBody CartReservationRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long sellerId = (Long) authentication.getPrincipal();
        return ResponseEntity.ok(reservationService.replaceCart(tenantId, sellerId, request));
    }

    @DeleteMapping("/cart/{cartRef}")
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<Void> releaseCart(@PathVariable String cartRef) {
        Long tenantId = TenantContext.getCurrentTenant();
        reservationService.releaseCart(tenantId, cartRef);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/availability/{productId}")
    @PreAuthorize("hasPermission(null, 'sales:create')")
    public ResponseEntity<Map<String, Object>> availability(@PathVariable Long productId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(reservationService.availability(tenantId, productId));
    }
}
