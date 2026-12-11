package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import duka.calpectechnologies.co.ke.repository.SaleRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPackageRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionPaymentRequestRepository;
import duka.calpectechnologies.co.ke.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Pay-as-you-use billing follows each tenant's own cycle: a month from the
 * date the package started, plus the package grace days. When the grace ends
 * the tenant is locked and a bill covers every sale made in that window. Once
 * the bill is paid the next cycle restarts from the payment date, so days
 * spent locked are never charged. Cycles without sales roll forward silently.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommissionBillingService {

    private static final int DEFAULT_GRACE_DAYS = 3;

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPaymentRequestRepository paymentRequestRepository;
    private final SubscriptionPackageRepository packageRepository;
    private final SaleRepository saleRepository;

    @Scheduled(cron = "0 30 0 * * *")
    @Transactional
    public void processDueCycles() {
        int generated = 0;
        for (Subscription subscription : subscriptionRepository.findByBillingType(BillingType.COMMISSION)) {
            if (generateFor(subscription)) {
                generated++;
            }
        }
        if (generated > 0) {
            log.info("Auto commission billing generated {} bill(s)", generated);
        }
    }

    private boolean generateFor(Subscription subscription) {
        if (subscription.getTenant() == null || subscription.getPackageId() == null
                || subscription.getStatus() != Subscription.SubscriptionStatus.ACTIVE
                || subscription.getStartDate() == null || subscription.getEndDate() == null) {
            return false;
        }
        Long tenantId = subscription.getTenant().getId();
        if (paymentRequestRepository.existsByTenantIdAndStatus(
                tenantId, SubscriptionPaymentRequest.RequestStatus.PENDING)) {
            return false;
        }
        SubscriptionPackage pkg = packageRepository.findById(subscription.getPackageId()).orElse(null);
        if (pkg == null) {
            return false;
        }
        int graceDays = pkg.getGraceDays() != null ? Math.max(0, pkg.getGraceDays()) : DEFAULT_GRACE_DAYS;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cycleStart = subscription.getStartDate();
        LocalDateTime cycleEnd = subscription.getEndDate();
        boolean rolled = false;

        while (!now.isBefore(cycleEnd.plusDays(graceDays))) {
            LocalDateTime billedThrough = cycleEnd.plusDays(graceDays);
            BigDecimal amount = saleRepository.sumPlatformCommission(tenantId, cycleStart, billedThrough);
            amount = amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            if (amount.signum() > 0) {
                if (rolled) {
                    subscriptionRepository.save(subscription);
                }
                if (!paymentRequestRepository.existsByTenantIdAndKindAndPeriodStart(
                        tenantId, SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                        cycleStart.toLocalDate())) {
                    saveBill(subscription, pkg, tenantId, cycleStart, billedThrough, amount);
                    return true;
                }
                return false;
            }

            // Nothing was sold in this window: move the cycle forward instead of billing.
            cycleStart = cycleEnd;
            cycleEnd = cycleEnd.plusMonths(1);
            subscription.setStartDate(cycleStart);
            subscription.setEndDate(cycleEnd);
            rolled = true;
        }

        if (rolled) {
            subscriptionRepository.save(subscription);
        }
        return false;
    }

    private void saveBill(Subscription subscription, SubscriptionPackage pkg, Long tenantId,
                          LocalDateTime cycleStart, LocalDateTime billedThrough, BigDecimal amount) {
        YearMonth month = YearMonth.from(cycleStart);
        paymentRequestRepository.save(SubscriptionPaymentRequest.builder()
                .tenantId(tenantId)
                .tenantName(subscription.getTenant().getName())
                .packageId(pkg.getId())
                .packageName(pkg.getName())
                .amount(amount)
                .status(SubscriptionPaymentRequest.RequestStatus.PENDING)
                .kind(SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL)
                .billingPeriod(month.toString())
                .periodStart(cycleStart.toLocalDate())
                .periodEnd(billedThrough.toLocalDate())
                .note("Commission for " + cycleStart.toLocalDate() + " to "
                        + billedThrough.toLocalDate().minusDays(1) + " ("
                        + month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                        + " " + month.getYear() + " cycle)")
                .requestedByName("System")
                .build());
    }
}
