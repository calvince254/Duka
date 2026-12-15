package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.ShopLocation;
import duka.calpectechnologies.co.ke.dto.TenantSettingsRequest;
import duka.calpectechnologies.co.ke.dto.TenantSettingsResponse;
import duka.calpectechnologies.co.ke.entity.TenantSettings;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.TenantSettingsRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import duka.calpectechnologies.co.ke.util.BusinessTypes;
import duka.calpectechnologies.co.ke.util.ShopLocations;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TenantSettingsService {
    
    private final TenantSettingsRepository tenantSettingsRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final BusinessTypeCatalogService businessTypeCatalogService;
    
    public TenantSettingsService(TenantSettingsRepository tenantSettingsRepository,
                                 UserRepository userRepository,
                                 AuditLogService auditLogService,
                                 BusinessTypeCatalogService businessTypeCatalogService) {
        this.tenantSettingsRepository = tenantSettingsRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.businessTypeCatalogService = businessTypeCatalogService;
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
        if (request.getBusinessLocations() != null) {
            List<ShopLocation> locations = cleanLocations(request.getBusinessLocations());
            settings.setBusinessLocations(ShopLocations.write(locations));
            // Receipts still print one address: keep it in step with the first listed address.
            locations.stream()
                    .map(ShopLocation::getAddress)
                    .filter(address -> address != null && !address.isBlank())
                    .findFirst()
                    .ifPresent(settings::setBusinessAddress);
        }
        if (request.getBusinessTypes() != null) {
            List<String> cleanedTypes = BusinessTypes.cleanAgainst(request.getBusinessTypes(),
                    businessTypeCatalogService.effective());
            if (cleanedTypes.isEmpty()) {
                throw new BadRequestException("Pick at least one shop type.");
            }
            settings.setBusinessTypes(BusinessTypes.write(cleanedTypes));
        }
        if (request.getTaxId() != null) {
            settings.setTaxId(request.getTaxId());
        }
        if (request.getTaxRate() != null) {
            settings.setTaxRate(request.getTaxRate());
        }
        boolean hasAddress = settings.getBusinessAddress() != null && !settings.getBusinessAddress().isBlank();
        if (!hasAddress && ShopLocations.read(settings.getBusinessLocations()).isEmpty()) {
            throw new BadRequestException(
                    "Add your shop location before you start selling.");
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
    
    private List<ShopLocation> cleanLocations(List<ShopLocation> locations) {
        if (locations.size() > 10) {
            throw new BadRequestException("Add at most 10 shop locations.");
        }
        List<ShopLocation> cleaned = new ArrayList<>();
        for (ShopLocation location : ShopLocations.normalize(locations)) {
            if (location == null) {
                continue;
            }
            String name = location.getName() == null ? null : location.getName().trim();
            String address = location.getAddress() == null ? null : location.getAddress().trim();
            String phone = location.getPhone() == null ? null : location.getPhone().trim();
            if ((name == null || name.isEmpty())
                    && (address == null || address.isEmpty())
                    && (phone == null || phone.isEmpty())) {
                continue;
            }
            if (name != null && name.length() > 120) {
                throw new BadRequestException("A shop name must be at most 120 characters.");
            }
            if (address != null && address.length() > 300) {
                throw new BadRequestException("A shop address must be at most 300 characters.");
            }
            if (phone != null && phone.length() > 50) {
                throw new BadRequestException("A shop phone must be at most 50 characters.");
            }
            cleaned.add(new ShopLocation(
                    name == null || name.isEmpty() ? null : name,
                    address == null || address.isEmpty() ? null : address,
                    phone == null || phone.isEmpty() ? null : phone));
        }
        return cleaned;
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
        map.put("businessLocations", settings.getBusinessLocations());
        map.put("businessTypes", settings.getBusinessTypes());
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
        response.setBusinessLocations(ShopLocations.read(settings.getBusinessLocations()));
        response.setBusinessTypes(BusinessTypes.read(settings.getBusinessTypes()));
        response.setTaxId(settings.getTaxId());
        response.setTaxRate(settings.getTaxRate());
        response.setUpdatedAt(settings.getUpdatedAt());
        return response;
    }
}
