package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.AddVariantsRequest;
import duka.calpectechnologies.co.ke.dto.ProductBatchRequest;
import duka.calpectechnologies.co.ke.dto.ProductImageResponse;
import duka.calpectechnologies.co.ke.dto.ProductOnlineRequest;
import duka.calpectechnologies.co.ke.dto.ProductRequest;
import duka.calpectechnologies.co.ke.dto.ProductResponse;
import duka.calpectechnologies.co.ke.dto.StockLotResponse;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.service.ProductImageService;
import duka.calpectechnologies.co.ke.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductImageService productImageService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<ProductResponse>> getAllProducts() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getAllProducts(tenantId));
    }

    @GetMapping("/catalog")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<ProductResponse>> getCatalogForSync() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getAllProductsForSync(tenantId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<ProductResponse> getProduct(@PathVariable Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getProduct(id, tenantId));
    }

    @GetMapping("/qr/{qrCode}")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<ProductResponse> getProductByQrCode(@PathVariable String qrCode) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getProductByQrCode(qrCode, tenantId));
    }

    @PostMapping
    @PreAuthorize("hasPermission(null, 'inventory:create')")
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        ProductResponse response = productService.createProduct(request, tenantId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/batch")
    @PreAuthorize("hasPermission(null, 'inventory:create')")
    public ResponseEntity<List<ProductResponse>> createProductGroup(
            @Valid @RequestBody ProductBatchRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.createProductGroup(request, tenantId));
    }

    @PostMapping("/{id}/variants")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<ProductResponse>> addVariants(
            @PathVariable Long id,
            @Valid @RequestBody AddVariantsRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(
                productService.addVariantsToProduct(id, request.getLabels(), tenantId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.updateProduct(id, request, tenantId));
    }

    @PutMapping("/{id}/online")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<ProductResponse>> setOnline(
            @PathVariable Long id,
            @RequestBody ProductOnlineRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.setOnline(id, request, tenantId));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'inventory:delete')")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        productService.deleteProduct(id, tenantId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/images")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<ProductImageResponse>> uploadProductImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "replaceImageId", required = false) Long replaceImageId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productImageService.storeImage(id, tenantId, file, replaceImageId));
    }

    @PostMapping("/{id}/images/{imageId}/primary")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<ProductImageResponse>> setPrimaryImage(
            @PathVariable Long id, @PathVariable Long imageId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productImageService.setPrimary(id, imageId, tenantId));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasPermission(null, 'inventory:edit')")
    public ResponseEntity<List<ProductImageResponse>> deleteProductImage(
            @PathVariable Long id, @PathVariable Long imageId) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productImageService.deleteImage(id, imageId, tenantId));
    }

    @GetMapping("/stock-lots")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<StockLotResponse>> getOpenStockLots(@RequestParam("ids") List<Long> ids) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getOpenStockLots(ids, tenantId));
    }

    @GetMapping("/search")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<ProductResponse>> searchProducts(@RequestParam String q) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.searchProducts(tenantId, q));
    }

    @GetMapping("/categories")
    @PreAuthorize("hasPermission(null, 'inventory:view')")
    public ResponseEntity<List<String>> getCategories() {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getCategories(tenantId));
    }

    @GetMapping("/low-stock")
    @PreAuthorize("hasPermission(null, 'monitoring:view')")
    public ResponseEntity<List<ProductResponse>> getLowStockProducts(
            @RequestParam(defaultValue = "10") Integer threshold) {
        Long tenantId = TenantContext.getCurrentTenant();
        return ResponseEntity.ok(productService.getLowStockProducts(tenantId, threshold));
    }
}
