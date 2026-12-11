package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.TenantSettingsRequest;
import duka.calpectechnologies.co.ke.dto.TenantSettingsResponse;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
public class TenantSettingsService {
    
    private final TenantSettingsRepository tenantSettingsRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    
    public TenantSettingsService(TenantSettingsRepository tenantSettingsRepository,
                                 UserRepository userRepository,
                                 AuditLogService auditLogService) {
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
    }
    
    public TenantSettingsResponse getCurrentTenantSettings() {
        Long tenantId = TenantContext.getCurrentTenant();
        return tenantSettingsRepository.findByTenantId(tenantId)
                .map(this::toResponse)
                .orElseGet(() -> {
                    // Create default settings if not exists
                    TenantSettings settings = createDefaultSettings(tenantId);
                    return toResponse(tenantSettingsRepository.save(settings));
                });
    }
    
    public TenantSettingsResponse getSettingsByTenantId(Long tenantId) {
        return tenantSettingsRepository.findByTenantId(tenantId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant settings not found for tenant: " + tenantId));
    }
    
    @Transactional
    public TenantSettingsResponse updateSettings(TenantSettingsRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElseGet(() -> createDefaultSettings(tenantId));
        Map<String, Object> before = snapshot(settings);
        
        if (request.getSyncMode() != null) {
            if (request.getSyncMode() == TenantSettings.SyncMode.SINGLE_SELLER
                    && userRepository.countSellersByTenantId(tenantId) > 1) {
                throw new BadRequestException(
                        "Single Seller sync allows only one person to sell. "
                                + "Turn off selling for other staff before switching.");
            }
            settings.setSyncMode(request.getSyncMode());
        }
        if (request.getCurrency() != null) {
            settings.setCurrency(request.getCurrency());
        }
        if (request.getLowStockThreshold() != null) {
            settings.setLowStockThreshold(request.getLowStockThreshold());
        }
        if (request.getReceiptHeader() != null) {
            settings.setReceiptHeader(request.getReceiptHeader());
        }
        if (request.getBusinessName() != null) {
            settings.setBusinessName(request.getBusinessName());
        }
        if (request.getBusinessPhone() != null) {
            settings.setBusinessPhone(request.getBusinessPhone());
        }
        if (request.getBusinessAddress() != null) {
            settings.setBusinessAddress(request.getBusinessAddress());
        }
        if (request.getTaxId() != null) {
            settings.setTaxId(request.getTaxId());
        }
        if (request.getTaxRate() != null) {
            settings.setTaxRate(request.getTaxRate());
        }
        
        TenantSettings saved = tenantSettingsRepository.save(settings);
        auditLogService.recordTenantAction("settings", tenantId, "UPDATE",
                "Business settings updated", before, snapshot(saved));
        return toResponse(saved);
    }
    
    @Transactional
    public TenantSettingsResponse updateReceiptFooter(Long tenantId, String receiptFooter) {
        TenantSettings settings = tenantSettingsRepository.findByTenantId(tenantId)
                .orElseGet(() -> createDefaultSettings(tenantId));
        Map<String, Object> before = snapshot(settings);
        settings.setReceiptFooter(receiptFooter);
        TenantSettings saved = tenantSettingsRepository.save(settings);
        Map<String, Object> after = snapshot(saved);
        after.put("tenantId", tenantId);
        auditLogService.recordPlatformAction("settings", tenantId, "UPDATE",
                "Receipt footer updated for tenant " + tenantId, before, after);
        return toResponse(saved);
    }
    
    @Transactional
    public TenantSettings createDefaultSettingsForTenant(Long tenantId) {
        if (tenantSettingsRepository.existsByTenantId(tenantId)) {
            return tenantSettingsRepository.findByTenantId(tenantId).get();
        }
        return tenantSettingsRepository.save(createDefaultSettings(tenantId));
    }
    
    private TenantSettings createDefaultSettings(Long tenantId) {
        return TenantSettings.builder()
                .tenantId(tenantId)
                .currency("KES")
                .syncMode(TenantSettings.SyncMode.SINGLE_SELLER)
                .lowStockThreshold(10)
                .build();
    }
    
    private Map<String, Object> snapshot(TenantSettings settings) {
        Map<String, Object> map = new HashMap<>();
        map.put("syncMode", settings.getSyncMode() != null ? settings.getSyncMode().name() : null);
        map.put("currency", settings.getCurrency());
        map.put("lowStockThreshold", settings.getLowStockThreshold());
        map.put("receiptHeader", settings.getReceiptHeader());
        map.put("receiptFooter", settings.getReceiptFooter());
        map.put("businessName", settings.getBusinessName());
        map.put("businessPhone", settings.getBusinessPhone());
        map.put("businessAddress", settings.getBusinessAddress());
        map.put("taxId", settings.getTaxId());
        map.put("taxRate", settings.getTaxRate());
        return map;
    }
    
    private TenantSettingsResponse toResponse(TenantSettings settings) {
        TenantSettingsResponse response = new TenantSettingsResponse();
        response.setId(settings.getTenantId());
        response.setTenantId(settings.getTenantId());
        response.setSyncMode(settings.getSyncMode());
        response.setCurrency(settings.getCurrency());
        response.setLowStockThreshold(settings.getLowStockThreshold());
        response.setReceiptHeader(settings.getReceiptHeader());
        response.setReceiptFooter(settings.getReceiptFooter());
        response.setBusinessName(settings.getBusinessName());
        response.setBusinessPhone(settings.getBusinessPhone());
        response.setBusinessAddress(settings.getBusinessAddress());
        response.setTaxId(settings.getTaxId());
        response.setTaxRate(settings.getTaxRate());
        response.setUpdatedAt(settings.getUpdatedAt());
        return response;
    }
}
