package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.*;
import duka.calpectechnologies.co.ke.entity.Product;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.DuplicateSaleReferenceException;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.StockReservationRepository;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SyncService {
    
    private final ProductRepository productRepository;
    private final TenantSettingsRepository tenantSettingsRepository;
    private final StockReservationRepository stockReservationRepository;
    private final SaleService saleService;
    private final OfflineSaleProcessor offlineSaleProcessor;
    private final TenantSettingsService tenantSettingsService;
    
    public SyncService(ProductRepository productRepository,
                       TenantSettingsRepository tenantSettingsRepository,
                       StockReservationRepository stockReservationRepository,
                       SaleService saleService,
                       OfflineSaleProcessor offlineSaleProcessor,
                       TenantSettingsService tenantSettingsService) {
        this.productRepository = productRepository;
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.stockReservationRepository = stockReservationRepository;
        this.saleService = saleService;
        this.offlineSaleProcessor = offlineSaleProcessor;
        this.tenantSettingsService = tenantSettingsService;
    }
    
    /**
     * Validate stock availability for real-time multi-seller mode.
     * Returns validation result for each item.
     */
    public StockValidationResponse validateStock(StockValidationRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        
        StockValidationResponse response = new StockValidationResponse();
        List<StockValidationResponse.StockValidationItem> items = new ArrayList<>();
        boolean allValid = true;
        
        for (StockValidationRequest.StockItem item : request.getItems()) {
            Product product = productRepository.findByIdAndTenantId(item.getProductId(), tenantId)
                    .orElse(null);
            
            StockValidationResponse.StockValidationItem validationItem = new StockValidationResponse.StockValidationItem();
            validationItem.setProductId(item.getProductId());
            validationItem.setRequestedQuantity(item.getQuantity());
            
            if (product == null) {
                validationItem.setAvailable(false);
                validationItem.setAvailableQuantity(0);
                validationItem.setProductName("Unknown Product");
                allValid = false;
            } else {
                long reserved = stockReservationRepository.sumActiveExcludingCart(
                        tenantId, item.getProductId(),
                        request.getCartRef() != null ? request.getCartRef() : "",
                        LocalDateTime.now());
                int onHand = product.getQuantity() == null ? 0 : product.getQuantity();
                int available = (int) Math.max(0, onHand - reserved);
                validationItem.setProductName(product.getName());
                validationItem.setAvailableQuantity(available);
                validationItem.setAvailable(available >= item.getQuantity());
                if (!validationItem.isAvailable()) {
                    allValid = false;
                }
            }
            
            items.add(validationItem);
        }
        
        response.setValid(allValid);
        response.setItems(items);
        return response;
    }
    
    /**
     * Full sync endpoint for mobile devices.
     * Accepts offline sales and returns updated products.
     */
    @Transactional
    public SyncResponse sync(SyncRequest request, Long userId) {
        Long tenantId = TenantContext.getCurrentTenant();
        LocalDateTime syncTime = LocalDateTime.now();
        
        SyncResponse response = new SyncResponse();
        response.setSyncTime(syncTime);
        
        // Get tenant settings to check sync mode
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElse(null);
        
        // Process offline sales
        List<SyncResponse.SyncedSaleResult> syncedSales = new ArrayList<>();
        List<SyncResponse.StockConflict> stockConflicts = new ArrayList<>();
        
        if (request.getOfflineSales() != null) {
            for (SyncRequest.OfflineSaleRequest offlineSale : request.getOfflineSales()) {
                SyncResponse.SyncedSaleResult result = processOfflineSale(offlineSale, tenantId, userId, settings, stockConflicts);
                syncedSales.add(result);
            }
        }
        
        response.setSyncedSales(syncedSales);
        response.setStockConflicts(stockConflicts);
        
        // Get updated products since last sync
        List<ProductResponse> updatedProducts = getUpdatedProducts(tenantId, request.getLastSyncTime(), request.getRequestedProductIds());
        response.setUpdatedProducts(updatedProducts);
        
        // Include current settings
        response.setSettings(tenantSettingsService.getCurrentTenantSettings());
        
        return response;
    }
    
    private SyncResponse.SyncedSaleResult processOfflineSale(SyncRequest.OfflineSaleRequest offlineSale,
                                                              Long tenantId,
                                                              Long userId,
                                                              TenantSettings settings,
                                                              List<SyncResponse.StockConflict> stockConflicts) {
        SyncResponse.SyncedSaleResult result = new SyncResponse.SyncedSaleResult();
        result.setOfflineId(offlineSale.getOfflineId());
        
        try {
            // Check stock availability for multi-seller mode
            if (settings != null && settings.getSyncMode() == TenantSettings.SyncMode.MULTI_SELLER_REALTIME) {
                for (SyncRequest.OfflineSaleLineItem lineItem : offlineSale.getLineItems()) {
                    Product product = productRepository.findByIdAndTenantId(lineItem.getProductId(), tenantId)
                            .orElse(null);
                    
                    if (product == null || product.getQuantity() < lineItem.getQuantity()) {
                        SyncResponse.StockConflict conflict = new SyncResponse.StockConflict();
                        conflict.setProductId(lineItem.getProductId());
                        conflict.setProductName(product != null ? product.getName() : "Unknown");
                        conflict.setRequestedQuantity(lineItem.getQuantity());
                        conflict.setAvailableQuantity(product != null ? product.getQuantity() : 0);
                        conflict.setOfflineSaleId(offlineSale.getOfflineId());
                        stockConflicts.add(conflict);
                        
                        result.setSuccess(false);
                        result.setError("Insufficient stock for product: " + (product != null ? product.getName() : lineItem.getProductId()));
                        return result;
                    }
                }
            }
            
            // Create sale request. The device reference (or a deterministic
            // fallback) makes retries idempotent, and the sale keeps the time
            // it was made offline instead of the upload time.
            SaleRequest saleRequest = new SaleRequest();
            saleRequest.setPaymentMethod(offlineSale.getPaymentMethod());
            saleRequest.setCustomerName(offlineSale.getCustomerName());
            saleRequest.setCustomerEmail(offlineSale.getCustomerEmail());
            saleRequest.setSaleTime(offlineSale.getSaleTime());
            String reference = offlineSale.getReferenceNumber();
            if (reference == null || reference.isBlank()) {
                String seed = offlineSale.getOfflineId() != null
                        ? offlineSale.getOfflineId()
                        : java.util.UUID.randomUUID().toString();
                reference = "OFF-" + tenantId + "-" + seed;
            }
            saleRequest.setReferenceNumber(reference.length() > 50
                    ? reference.substring(0, 50) : reference);
            
            List<SaleLineItemRequest> lineItems = offlineSale.getLineItems().stream()
                    .map(li -> {
                        SaleLineItemRequest item = new SaleLineItemRequest();
                        item.setProductId(li.getProductId());
                        item.setQuantity(li.getQuantity());
                        item.setUnitPrice(li.getUnitPrice());
                        return item;
                    })
                    .collect(Collectors.toList());
            saleRequest.setLineItems(lineItems);
            
            SaleResponse sale;
            try {
                sale = offlineSaleProcessor.process(saleRequest, userId, tenantId);
            } catch (DuplicateSaleReferenceException duplicate) {
                // The first upload committed but its response was lost.
                sale = saleService.createSale(saleRequest, userId, tenantId);
            }
            
            result.setSuccess(true);
            result.setServerId(sale.getId());
            
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError(e.getMessage());
        }
        
        return result;
    }
    
    private List<ProductResponse> getUpdatedProducts(Long tenantId, LocalDateTime lastSyncTime, List<Long> requestedProductIds) {
        List<Product> products;
        
        if (requestedProductIds != null && !requestedProductIds.isEmpty()) {
            // Get specific products
            products = productRepository.findAllById(requestedProductIds).stream()
                    .filter(p -> p.getTenantId().equals(tenantId))
                    .collect(Collectors.toList());
        } else if (lastSyncTime != null) {
            // Get products updated since last sync
            products = productRepository.findByTenantIdAndUpdatedAtAfter(tenantId, lastSyncTime);
        } else {
            // Get all active products for initial sync
            products = productRepository.findByTenantIdAndActiveTrue(tenantId);
        }
        
        return products.stream()
                .map(this::toProductResponse)
                .collect(Collectors.toList());
    }
    
    private ProductResponse toProductResponse(Product product) {
        ProductResponse response = new ProductResponse();
        response.setId(product.getId());
        response.setName(product.getName());
        response.setSku(product.getSku());
        response.setDescription(product.getDescription());
        response.setPrice(product.getPrice());
        response.setCostPrice(product.getCostPrice());
        response.setQuantity(product.getQuantity());
        response.setCategory(product.getCategory());
        response.setActive(product.isActive());
        response.setCreatedAt(product.getCreatedAt());
        response.setUpdatedAt(product.getUpdatedAt());
        return response;
    }
}
