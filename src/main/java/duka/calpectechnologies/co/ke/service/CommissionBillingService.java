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
import java.util.List;
import java.util.Locale;

/**
 * Pay-as-you-use billing follows each tenant's own cycle: a month from the
 * date the package started. The month's bill is issued as soon as the cycle
 * ends, and the package grace days are the window to clear it. The tenant is
 * locked when the grace ends, and the next month only starts once the bill is
 * paid (the cycle restarts from the payment date, so days spent waiting are
 * never charged). Cycles without sales roll forward silently.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommissionBillingService {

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

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cycleStart = subscription.getStartDate();
        LocalDateTime cycleEnd = subscription.getEndDate();
        BigDecimal credit = subscription.getCommissionCredit() != null
                ? subscription.getCommissionCredit() : BigDecimal.ZERO;
        boolean changed = false;

        while (!now.isBefore(cycleEnd)) {
            // A bill already exists for this period, whatever its outcome. A
            // rejected bill is not quietly re-issued by the scheduler.
            if (paymentRequestRepository.existsByTenantIdAndKindAndPeriodStart(
                    tenantId, SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                    cycleStart.toLocalDate())) {
                if (changed) {
                    subscriptionRepository.save(subscription);
                }
                return false;
            }

            // The bill is exactly for the month, issued at the start of grace.
            LocalDateTime billedThrough = cycleEnd;
            BigDecimal amount = saleRepository.sumPlatformCommission(tenantId, cycleStart, billedThrough);
            amount = amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            if (amount.signum() > 0) {
                // Commission refunded after an earlier bill was paid offsets this one.
                BigDecimal applied = credit.min(amount).setScale(2, RoundingMode.HALF_UP);
                BigDecimal net = amount.subtract(applied);
                credit = credit.subtract(applied);
                subscription.setCommissionCredit(credit.max(BigDecimal.ZERO));
                if (net.signum() > 0) {
                    saveBill(subscription, pkg, tenantId, cycleStart, billedThrough, net);
                    return true;
                }
                // Credit covered the whole month: roll forward like a no-sale month.
            }

            // Nothing was sold in this window (or credit covered it): move the
            // cycle forward instead of billing.
            cycleStart = cycleEnd;
            cycleEnd = cycleEnd.plusMonths(1);
            subscription.setStartDate(cycleStart);
            subscription.setEndDate(cycleEnd);
            changed = true;
        }

        if (changed) {
            subscriptionRepository.save(subscription);
        }
        return false;
    }

    /**
     * A refund removes the commission that sale contributed. If the covering
     * bill is still pending it is reduced; otherwise the amount becomes credit
     * that offsets the next monthly bill.
     */
    @Transactional
    public void applyRefundCredit(Long tenantId, duka.calpectechnologies.co.ke.entity.Sale sale,
                                  BigDecimal refundAmount) {
        if (sale == null || sale.getTotal() == null || sale.getTotal().signum() <= 0
                || sale.getPlatformCommission() == null || sale.getPlatformCommission().signum() <= 0
                || refundAmount == null || refundAmount.signum() <= 0) {
            return;
        }
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        if (subscription == null || subscription.getBillingType() != BillingType.COMMISSION) {
            return;
        }
        BigDecimal proportion = refundAmount.divide(sale.getTotal(), 8, RoundingMode.HALF_UP);
        BigDecimal commission = sale.getPlatformCommission()
                .multiply(proportion).setScale(4, RoundingMode.HALF_UP);
        if (commission.signum() <= 0) {
            return;
        }
        BigDecimal credit = (subscription.getCommissionCredit() != null
                ? subscription.getCommissionCredit() : BigDecimal.ZERO).add(commission);

        List<SubscriptionPaymentRequest> covering = paymentRequestRepository
                .findPendingBillsCoveringDay(tenantId, sale.getCreatedAt().toLocalDate());
        if (!covering.isEmpty()) {
            SubscriptionPaymentRequest bill = covering.get(0);
            BigDecimal applied = credit.min(bill.getAmount()).setScale(2, RoundingMode.HALF_UP);
            bill.setAmount(bill.getAmount().subtract(applied));
            credit = credit.subtract(applied);
            paymentRequestRepository.save(bill);
        }
        subscription.setCommissionCredit(credit.max(BigDecimal.ZERO));
        subscriptionRepository.save(subscription);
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
