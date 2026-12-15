package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.StoreDirectoryProductDetailResponse;
import duka.calpectechnologies.co.ke.dto.StoreDirectoryProductResponse;
import duka.calpectechnologies.co.ke.dto.StoreInfoResponse;
import duka.calpectechnologies.co.ke.dto.StoreInquiryCreateRequest;
import duka.calpectechnologies.co.ke.dto.StoreInquiryCreatedResponse;
import duka.calpectechnologies.co.ke.dto.StoreProductDetailResponse;
import duka.calpectechnologies.co.ke.dto.StoreProductResponse;
import duka.calpectechnologies.co.ke.service.BusinessTypeCatalogService;
import duka.calpectechnologies.co.ke.service.StoreInquiryService;
import duka.calpectechnologies.co.ke.service.StoreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/store")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;
    private final StoreInquiryService storeInquiryService;
    private final BusinessTypeCatalogService businessTypeCatalogService;

    @GetMapping("/directory")
    public ResponseEntity<List<StoreInfoResponse>> getDirectory() {
        return ResponseEntity.ok(storeService.getDirectory());
    }

    @GetMapping("/business-types")
    public ResponseEntity<List<String>> getBusinessTypes() {
        return ResponseEntity.ok(businessTypeCatalogService.effective());
    }

    @GetMapping("/directory/products")
    public ResponseEntity<List<StoreDirectoryProductResponse>> searchDirectoryProducts(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type) {
        return ResponseEntity.ok(storeService.searchDirectoryProducts(search, type));
    }

    @GetMapping("/directory/products/{slug}/{productName}")
    public ResponseEntity<StoreDirectoryProductDetailResponse> getDirectoryProduct(
            @PathVariable String slug, @PathVariable String productName) {
        return ResponseEntity.ok(storeService.getDirectoryProduct(slug, productName));
    }

    @GetMapping("/{slug}")
    public ResponseEntity<StoreInfoResponse> getStore(@PathVariable String slug) {
        return ResponseEntity.ok(storeService.getInfo(slug));
    }

    @GetMapping("/{slug}/products")
    public ResponseEntity<List<StoreProductResponse>> getProducts(@PathVariable String slug) {
        return ResponseEntity.ok(storeService.getProducts(slug));
    }

    @GetMapping("/{slug}/top-selling")
    public ResponseEntity<List<StoreProductResponse>> getTopSelling(
            @PathVariable String slug,
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(storeService.getTopSelling(slug, limit));
    }

    @GetMapping("/{slug}/products/{productId}")
    public ResponseEntity<StoreProductDetailResponse> getProduct(
            @PathVariable String slug, @PathVariable Long productId) {
        return ResponseEntity.ok(storeService.getProduct(slug, productId));
    }

    @PostMapping("/{slug}/inquiries")
    public ResponseEntity<StoreInquiryCreatedResponse> createInquiry(
            @PathVariable String slug, @Valid @RequestBody StoreInquiryCreateRequest request) {
        Long tenantId = storeService.resolveTenantId(slug);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(storeInquiryService.create(tenantId, request));
    }
}
