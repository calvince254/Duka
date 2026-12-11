package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.BulkRestockRequest;
import duka.calpectechnologies.co.ke.dto.ProductResponse;
import duka.calpectechnologies.co.ke.dto.RestockRequest;
import duka.calpectechnologies.co.ke.dto.RestockResponse;
import duka.calpectechnologies.co.ke.dto.StockMovementResponse;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.ProductService;
import duka.calpectechnologies.co.ke.service.ReceiptStorageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ContentDisposition;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

    private final ProductService productService;
    private final ReceiptStorageService receiptStorageService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<ProductResponse>> getInventory() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getInventoryProducts(tenantId));
    }

    @GetMapping("/{productId}/movements")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<StockMovementResponse>> getStockHistory(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "10") Integer limit) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getStockHistory(productId, tenantId, limit));
    }

    @PostMapping("/{productId}/restock")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<RestockResponse> restockProduct(
            @PathVariable Long productId,
            @Valid @RequestBody RestockRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.restockProduct(productId, request, userId, tenantId));
    }

    @PostMapping("/restock-batch")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<RestockResponse>> restockProducts(
            @Valid @RequestBody BulkRestockRequest request,
            Authentication authentication) {
        Long tenantId = TenantContext.getCurrentTenant();
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.restockProducts(request, userId, tenantId));
    }

    @PostMapping("/receipts")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<Map<String, String>> uploadReceipt(@RequestParam("file") MultipartFile file) {
        Long tenantId = TenantContext.getCurrentTenant();
        String receiptPath = receiptStorageService.store(file, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("receiptPath", receiptPath));
    }

    @GetMapping("/receipts/{fileName}")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<Resource> getReceipt(@PathVariable String fileName) {
        Long tenantId = TenantContext.getCurrentTenant();
        Path file = receiptStorageService.load(fileName, tenantId);
        return ResponseEntity.ok()
                .contentType(mediaTypeFor(fileName))
                .contentLength(file.toFile().length())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(fileName).build().toString())
                .body(new FileSystemResource(file));
    }

    private static MediaType mediaTypeFor(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return MediaType.APPLICATION_PDF;
        if (lower.endsWith(".png")) return MediaType.IMAGE_PNG;
        if (lower.endsWith(".webp")) return MediaType.parseMediaType("image/webp");
        return MediaType.IMAGE_JPEG;
    }
}
