package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PlatformAnalyticsResponse;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.repository.ProductRepository;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPaymentRequestRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import duka.calpectechnologies.co.ke.repository.TenantRepository;
import duka.calpectechnologies.co.ke.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlatformAnalyticsService {

    private final TenantRepository tenantRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPackageRepository packageRepository;
    private final SubscriptionPaymentRequestRepository paymentRequestRepository;
    private final SaleRepository saleRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public PlatformAnalyticsResponse analytics(LocalDate from, LocalDate to, List<Long> tenantIds) {
        Set<Long> requested = tenantIds == null ? null : tenantIds.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
        final Set<Long> tenantFilter =
                requested == null || requested.isEmpty() ? null : requested;
        LocalDate startDate = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate endDate = to != null ? to : LocalDate.now();
        if (endDate.isBefore(startDate)) {
            LocalDate swap = startDate;
            startDate = endDate;
            endDate = swap;
        }
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.plusDays(1).atStartOfDay();

        List<SubscriptionPaymentRequest> approved = paymentRequestRepository
                .findByStatusAndResolvedAtBetweenOrderByResolvedAtDesc(
                        SubscriptionPaymentRequest.RequestStatus.APPROVED, start, end);
        if (tenantFilter != null) {
            approved = approved.stream()
                    .filter(request -> tenantFilter.contains(request.getTenantId()))
                    .toList();
        }

        Map<Long, PaymentAggregate> paymentsByTenant = new HashMap<>();
        List<PlatformAnalyticsResponse.PaymentRow> paymentRows = new ArrayList<>();
        for (SubscriptionPaymentRequest request : approved) {
            PaymentAggregate aggregate = paymentsByTenant.computeIfAbsent(
                    request.getTenantId(), id -> new PaymentAggregate());
            aggregate.count++;
            aggregate.total = aggregate.total.add(
                    request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO);
            paymentRows.add(new PlatformAnalyticsResponse.PaymentRow(
                    request.getId(),
                    request.getTenantId(),
                    request.getTenantName(),
                    request.getKind() != null ? request.getKind().name() : "PACKAGE",
                    request.getPackageName(),
                    request.getAmount() != null ? request.getAmount() : BigDecimal.ZERO,
                    request.getResolvedAt(),
                    request.getResolvedByName()));
        }

        Map<Long, SaleAggregate> salesByTenant = new HashMap<>();
        for (Object[] row : saleRepository.tenantTotalsInRange(start, end)) {
            Long id = ((Number) row[0]).longValue();
            salesByTenant.put(id, new SaleAggregate(
                    ((Number) row[1]).longValue(),
                    row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO,
                    row[3] != null ? (BigDecimal) row[3] : BigDecimal.ZERO,
                    row[4] != null ? (LocalDateTime) row[4] : null));
        }

        List<Tenant> tenants = tenantFilter != null
                ? tenantRepository.findAllById(tenantFilter).stream()
                    .sorted(Comparator.comparing(Tenant::getName, String.CASE_INSENSITIVE_ORDER))
                    .toList()
                : tenantRepository.findAllByOrderByNameAsc();
        Map<Long, Subscription> subscriptions = subscriptionRepository.findAll().stream()
                .collect(Collectors.toMap(
                        subscription -> subscription.getTenant().getId(),
                        subscription -> subscription,
                        (left, right) -> left));
        Map<Long, SubscriptionPackage> packages = packageRepository.findAll().stream()
                .collect(Collectors.toMap(SubscriptionPackage::getId, pkg -> pkg));

        List<PlatformAnalyticsResponse.TenantUsage> usage = new ArrayList<>();
        for (Tenant tenant : tenants) {
            Subscription subscription = subscriptions.get(tenant.getId());
            SubscriptionPackage pkg = subscription != null && subscription.getPackageId() != null
                    ? packages.get(subscription.getPackageId()) : null;
            SaleAggregate sale = salesByTenant.getOrDefault(tenant.getId(), SaleAggregate.EMPTY);
            PaymentAggregate payment = paymentsByTenant.getOrDefault(
                    tenant.getId(), PaymentAggregate.EMPTY);
            usage.add(new PlatformAnalyticsResponse.TenantUsage(
                    tenant.getId(),
                    tenant.getName(),
                    tenant.isActive(),
                    pkg != null ? pkg.getName() : null,
                    subscription != null && subscription.getBillingType() != null
                            ? subscription.getBillingType().name() : null,
                    subscription != null && subscription.getStatus() != null
                            ? subscription.getStatus().name() : null,
                    subscription != null ? subscription.getEndDate() : null,
                    userRepository.countByTenantId(tenant.getId()),
                    userRepository.countSellersByTenantId(tenant.getId()),
                    productRepository.countByTenantIdAndActiveTrue(tenant.getId()),
                    sale.count,
                    sale.total,
                    sale.commission,
                    sale.lastSaleAt,
                    payment.count,
                    payment.total));
        }

        BigDecimal salesTotal = tenantFilter != null
                ? usage.stream().map(PlatformAnalyticsResponse.TenantUsage::salesTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                : saleRepository.sumTotalInRange(start, end);
        long salesCount = tenantFilter != null
                ? usage.stream().mapToLong(PlatformAnalyticsResponse.TenantUsage::salesCount).sum()
                : saleRepository.countCompletedInRange(start, end);
        BigDecimal commissionTotal = tenantFilter != null
                ? usage.stream().map(PlatformAnalyticsResponse.TenantUsage::commission)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                : saleRepository.sumCommissionInRange(start, end);
        BigDecimal paymentTotal = paymentRows.stream()
                .map(PlatformAnalyticsResponse.PaymentRow::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new PlatformAnalyticsResponse(startDate, endDate,
                paymentTotal, paymentRows.size(),
                salesTotal, salesCount, commissionTotal,
                usage, paymentRows);
    }

    private record SaleAggregate(long count, BigDecimal total, BigDecimal commission,
                                 LocalDateTime lastSaleAt) {
        static final SaleAggregate EMPTY =
                new SaleAggregate(0, BigDecimal.ZERO, BigDecimal.ZERO, null);
    }

    private static final class PaymentAggregate {
        long count;
        BigDecimal total = BigDecimal.ZERO;
        static final PaymentAggregate EMPTY = new PaymentAggregate();
    }
}
