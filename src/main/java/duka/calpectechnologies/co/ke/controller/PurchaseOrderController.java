package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.PurchaseOrderRequest;
import duka.calpectechnologies.co.ke.dto.PurchaseOrderResponse;
import duka.calpectechnologies.co.ke.dto.ReceiveOrderRequest;
import duka.calpectechnologies.co.ke.entity.PurchaseOrder;
import duka.calpectechnologies.co.ke.security.JwtTokenProvider;
import duka.calpectechnologies.co.ke.service.PurchaseOrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/orders")
public class PurchaseOrderController {
    
    private final PurchaseOrderService purchaseOrderService;
    private final JwtTokenProvider jwtTokenProvider;
    
    public PurchaseOrderController(PurchaseOrderService purchaseOrderService,
                                    JwtTokenProvider jwtTokenProvider) {
        this.purchaseOrderService = purchaseOrderService;
        this.jwtTokenProvider = jwtTokenProvider;
    }
    
    @GetMapping
    @PreAuthorize("hasPermission(null, 'orders:view')")
    public ResponseEntity<Page<PurchaseOrderResponse>> getAllOrders(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(purchaseOrderService.getAllOrders(pageable));
    }
    
    @GetMapping("/search")
    @PreAuthorize("hasPermission(null, 'orders:view')")
    public ResponseEntity<Page<PurchaseOrderResponse>> searchOrders(
            @RequestParam(required = false) PurchaseOrder.PurchaseOrderStatus status,
            @RequestParam(required = false) String supplierName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(purchaseOrderService.searchOrders(status, supplierName, startDate, endDate, pageable));
    }
    
    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'orders:view')")
    public ResponseEntity<PurchaseOrderResponse> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.getOrderById(id));
    }
    
    @PostMapping
    @PreAuthorize("hasPermission(null, 'orders:create')")
    public ResponseEntity<PurchaseOrderResponse> createOrder(
            @Valid @RequestBody PurchaseOrderRequest request,
            @RequestHeader("Authorization") String authHeader) {
        Long userId = extractUserId(authHeader);
        return ResponseEntity.ok(purchaseOrderService.createOrder(request, userId));
    }
    
    @PutMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'orders:edit')")
    public ResponseEntity<PurchaseOrderResponse> updateOrder(
            @PathVariable Long id,
            @Valid @RequestBody PurchaseOrderRequest request) {
        return ResponseEntity.ok(purchaseOrderService.updateOrder(id, request));
    }
    
    @PostMapping("/{id}/receive")
    @PreAuthorize("hasPermission(null, 'orders:receive')")
    public ResponseEntity<PurchaseOrderResponse> receiveOrder(
            @PathVariable Long id,
            @Valid @RequestBody ReceiveOrderRequest request,
            @RequestHeader("Authorization") String authHeader) {
        Long userId = extractUserId(authHeader);
        return ResponseEntity.ok(purchaseOrderService.receiveOrder(id, request, userId));
    }
    
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasPermission(null, 'orders:edit')")
    public ResponseEntity<PurchaseOrderResponse> cancelOrder(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseOrderService.cancelOrder(id));
    }
    
    @GetMapping("/pending/count")
    @PreAuthorize("hasPermission(null, 'orders:view')")
    public ResponseEntity<Long> countPendingOrders() {
        return ResponseEntity.ok(purchaseOrderService.countPendingOrders());
    }
    
    private Long extractUserId(String authHeader) {
        String token = authHeader.substring(7);
        return jwtTokenProvider.getUserIdFromToken(token);
    }
}
