package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PackageMutationResponse;
import duka.calpectechnologies.co.ke.dto.SubscriptionPackageRequest;
import duka.calpectechnologies.co.ke.dto.SubscriptionPackageResponse;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPaymentRequestRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SubscriptionPackageService {

    private final SubscriptionPackageRepository packageRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPaymentRequestRepository paymentRequestRepository;
    private final TenantSubscriptionService tenantSubscriptionService;
    private final AuditLogService auditLogService;

    public List<SubscriptionPackageResponse> listAll() {
        return packageRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(pkg -> SubscriptionPackageResponse.from(
                        pkg, subscriptionRepository.countByPackageId(pkg.getId())))
                .toList();
    }

    public List<SubscriptionPackageResponse> listActive() {
        return packageRepository.findByActiveTrueOrderBySortOrderAscIdAsc().stream()
                .map(SubscriptionPackageResponse::from)
                .toList();
    }

    @Transactional
    public SubscriptionPackageResponse create(SubscriptionPackageRequest request) {
        String code = normalizeCode(request.getCode(), request.getName());
        packageRepository.findByCode(code).ifPresent(existing -> {
            throw new BadRequestException("A package with code " + code + " already exists");
        });
        SubscriptionPackage pkg = SubscriptionPackage.builder()
                .code(code)
                .name(request.getName().trim())
                .billingType(request.getBillingType())
                .sortOrder(request.getSortOrder() != null ? request.getSortOrder() : 0)
                .active(request.getActive() == null || request.getActive())
                .build();
        applyTypeFields(pkg, request);
        SubscriptionPackage saved = packageRepository.save(pkg);
        auditLogService.recordPlatformAction("package", saved.getId(), "CREATE",
                "Package " + saved.getName() + " created", null, snapshot(saved));
        return SubscriptionPackageResponse.from(saved);
    }

    @Transactional
    public SubscriptionPackageResponse update(Long id, SubscriptionPackageRequest request) {
        SubscriptionPackage pkg = packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + id));
        Map<String, Object> before = snapshot(pkg);
        pkg.setName(request.getName().trim());
        pkg.setBillingType(request.getBillingType());
        pkg.setDescription(request.getDescription());
        if (request.getActive() != null) {
            pkg.setActive(request.getActive());
        }
        if (request.getSortOrder() != null) {
            pkg.setSortOrder(request.getSortOrder());
        }
        applyTypeFields(pkg, request);
        SubscriptionPackage saved = packageRepository.save(pkg);
        auditLogService.recordPlatformAction("package", saved.getId(), "UPDATE",
                "Package " + saved.getName() + " updated", before, snapshot(saved));
        return SubscriptionPackageResponse.from(saved);
    }

    @Transactional
    public SubscriptionPackageResponse toggleActive(Long id) {
        SubscriptionPackage pkg = packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + id));
        if (pkg.isActive() && isTrial(pkg)) {
            throw new BadRequestException(
                    "The trial package is the default for new tenants and cannot be deactivated.");
        }
        pkg.setActive(!pkg.isActive());
        SubscriptionPackage saved = packageRepository.save(pkg);
        auditLogService.recordPlatformAction("package", saved.getId(),
                saved.isActive() ? "ACTIVATE" : "DEACTIVATE",
                "Package " + saved.getName() + (saved.isActive() ? " activated" : " deactivated"),
                Map.of("active", !saved.isActive()), Map.of("active", saved.isActive()));
        return SubscriptionPackageResponse.from(saved);
    }

    @Transactional
    public PackageMutationResponse deactivate(Long id, Long replacementPackageId) {
        SubscriptionPackage pkg = packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + id));
        if (isTrial(pkg)) {
            throw new BadRequestException(
                    "The trial package is the default for new tenants and cannot be deactivated.");
        }
        int moved = subscriptionRepository.findByPackageId(pkg.getId()).size();
        Map<String, Object> before = snapshot(pkg);
        SubscriptionPackage replacement = migrateSubscribers(pkg, replacementPackageId);
        pkg.setActive(false);
        packageRepository.save(pkg);
        auditLogService.recordPlatformAction("package", pkg.getId(), "DEACTIVATE",
                "Package " + pkg.getName() + " deactivated"
                        + (moved > 0 ? ", " + moved + " tenant(s) moved" : ""),
                before, snapshot(pkg));
        return PackageMutationResponse.builder()
                .packageName(pkg.getName())
                .migratedTenants(moved)
                .replacementPackageName(replacement != null ? replacement.getName() : null)
                .build();
    }

    @Transactional
    public PackageMutationResponse delete(Long id, Long replacementPackageId) {
        SubscriptionPackage pkg = packageRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Package not found: " + id));
        if (isTrial(pkg)) {
            throw new BadRequestException(
                    "The trial package is the default for new tenants and cannot be deleted.");
        }
        int moved = subscriptionRepository.findByPackageId(pkg.getId()).size();
        Map<String, Object> before = snapshot(pkg);
        SubscriptionPackage replacement = migrateSubscribers(pkg, replacementPackageId);
        packageRepository.delete(pkg);
        auditLogService.recordPlatformAction("package", id, "DELETE",
                "Package " + before.get("name") + " deleted", before, null);
        return PackageMutationResponse.builder()
                .packageName(pkg.getName())
                .migratedTenants(moved)
                .replacementPackageName(replacement != null ? replacement.getName() : null)
                .build();
    }

    private SubscriptionPackage migrateSubscribers(SubscriptionPackage pkg, Long replacementPackageId) {
        List<Subscription> subscribers = subscriptionRepository.findByPackageId(pkg.getId());
        List<SubscriptionPaymentRequest> pendingBills = paymentRequestRepository
                .findByPackageIdAndKindAndStatus(pkg.getId(),
                        SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                        SubscriptionPaymentRequest.RequestStatus.PENDING);

        if (subscribers.isEmpty() && pendingBills.isEmpty()) {
            rejectPendingPackageRequests(pkg);
            return null;
        }
        if (replacementPackageId == null) {
            throw new BadRequestException(
                    subscribers.size() + " tenant" + (subscribers.size() == 1 ? " is" : "s are")
                            + " using " + pkg.getName()
                            + ". Choose the package they should be moved to first.");
        }
        SubscriptionPackage replacement = packageRepository.findById(replacementPackageId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Replacement package not found: " + replacementPackageId));
        if (replacement.getId().equals(pkg.getId())) {
            throw new BadRequestException("Choose a different package to move the tenants to");
        }
        if (!replacement.isActive()) {
            throw new BadRequestException("The replacement package must be active");
        }

        for (Subscription subscription : subscribers) {
            tenantSubscriptionService.applyPackage(subscription, replacement);
        }
        subscriptionRepository.saveAll(subscribers);

        for (SubscriptionPaymentRequest bill : pendingBills) {
            bill.setPackageId(replacement.getId());
            bill.setPackageName(replacement.getName());
            bill.setNote(bill.getNote() != null ? bill.getNote() : "Monthly commission bill");
        }
        paymentRequestRepository.saveAll(pendingBills);

        rejectPendingPackageRequests(pkg);
        return replacement;
    }

    private void rejectPendingPackageRequests(SubscriptionPackage pkg) {
        List<SubscriptionPaymentRequest> pending = paymentRequestRepository
                .findByPackageIdAndStatus(pkg.getId(),
                        SubscriptionPaymentRequest.RequestStatus.PENDING).stream()
                .filter(request -> request.getKind() == SubscriptionPaymentRequest.RequestKind.PACKAGE)
                .toList();
        if (pending.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (SubscriptionPaymentRequest request : pending) {
            request.setStatus(SubscriptionPaymentRequest.RequestStatus.REJECTED);
            request.setResolvedAt(now);
            request.setResolvedByName("System");
            request.setNote("Package " + pkg.getName()
                    + " is no longer available. Choose another package.");
        }
        paymentRequestRepository.saveAll(pending);
    }

    private boolean isTrial(SubscriptionPackage pkg) {
        return "TRIAL".equalsIgnoreCase(pkg.getCode());
    }

    private Map<String, Object> snapshot(SubscriptionPackage pkg) {
        Map<String, Object> map = new HashMap<>();
        map.put("name", pkg.getName());
        map.put("code", pkg.getCode());
        map.put("billingType", pkg.getBillingType() != null ? pkg.getBillingType().name() : null);
        map.put("price", pkg.getPrice());
        map.put("commissionPercent", pkg.getCommissionPercent());
        map.put("durationMonths", pkg.getDurationMonths());
        map.put("durationDays", pkg.getDurationDays());
        map.put("graceDays", pkg.getGraceDays());
        map.put("description", pkg.getDescription());
        map.put("active", pkg.isActive());
        return map;
    }

    private void applyTypeFields(SubscriptionPackage pkg, SubscriptionPackageRequest request) {
        pkg.setDescription(request.getDescription());
        applyGraceDays(pkg, request);
        switch (request.getBillingType()) {
            case TRIAL -> {
                pkg.setPrice(null);
                pkg.setCommissionPercent(null);
                pkg.setDurationMonths(null);
                pkg.setDurationDays(requirePositive(request.getDurationDays(), "Trial days"));
            }
            case COMMISSION -> {
                pkg.setPrice(null);
                pkg.setDurationMonths(null);
                pkg.setDurationDays(null);
                BigDecimal percent = request.getCommissionPercent();
                if (percent == null || percent.signum() <= 0
                        || percent.compareTo(BigDecimal.valueOf(100)) > 0) {
                    throw new BadRequestException("Commission percent must be greater than 0 and at most 100");
                }
                pkg.setCommissionPercent(percent);
            }
            case FIXED -> {
                pkg.setCommissionPercent(null);
                pkg.setDurationDays(null);
                BigDecimal price = request.getPrice();
                if (price == null || price.signum() <= 0) {
                    throw new BadRequestException("Package price must be greater than zero");
                }
                pkg.setPrice(price);
                pkg.setDurationMonths(requirePositive(request.getDurationMonths(), "Duration months"));
            }
        }
    }

    private void applyGraceDays(SubscriptionPackage pkg, SubscriptionPackageRequest request) {
        Integer grace = request.getGraceDays();
        if (grace != null) {
            if (grace < 0) {
                throw new BadRequestException("Grace days cannot be negative");
            }
            pkg.setGraceDays(grace);
        } else if (pkg.getGraceDays() == null) {
            pkg.setGraceDays(3);
        }
    }

    private Integer requirePositive(Integer value, String label) {
        if (value == null || value <= 0) {
            throw new BadRequestException(label + " must be greater than zero");
        }
        return value;
    }

    private String normalizeCode(String code, String name) {
        String base = (code == null || code.isBlank()) ? name : code;
        String normalized = base.trim().toUpperCase()
                .replaceAll("[^A-Z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
        if (normalized.isEmpty()) {
            throw new BadRequestException("Package code is required");
        }
        return normalized.length() > 30 ? normalized.substring(0, 30) : normalized;
    }
}
