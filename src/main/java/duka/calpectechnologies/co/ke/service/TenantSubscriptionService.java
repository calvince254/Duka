package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.PaymentRequestCreateRequest;
import duka.calpectechnologies.co.ke.dto.PaymentRequestResponse;
import duka.calpectechnologies.co.ke.dto.SubscriptionPackageResponse;
import duka.calpectechnologies.co.ke.dto.TenantLicenseResponse;
import duka.calpectechnologies.co.ke.dto.TenantPackageUpdateRequest;
import duka.calpectechnologies.co.ke.dto.TenantSubscriptionResponse;
import duka.calpectechnologies.co.ke.dto.TenantSubscriptionStatusResponse;
import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;
import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import duka.calpectechnologies.co.ke.entity.Tenant;
import duka.calpectechnologies.co.ke.entity.User;
import duka.calpectechnologies.co.ke.exception.BadRequestException;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.PlatformAdminRepository;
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
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TenantSubscriptionService {

    private static final int DEFAULT_GRACE_DAYS = 3;
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("d MMM y");

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPackageRepository packageRepository;
    private final SubscriptionPaymentRequestRepository paymentRequestRepository;
    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PlatformAdminRepository platformAdminRepository;
    private final SaleRepository saleRepository;
    private final AuditLogService auditLogService;

    public TenantSubscriptionResponse getOverview(Long tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        SubscriptionPackage currentPackage = packageOf(subscription);
        int graceDays = graceDays(currentPackage);
        LocalDateTime now = LocalDateTime.now();
        boolean locked = subscription != null && subscription.isLockedAt(now, graceDays);
        boolean inGrace = subscription != null && !locked && subscription.isInGraceAt(now, graceDays);
        LocalDateTime graceEndsAt = graceEndsAt(subscription, graceDays);

        List<SubscriptionPackageResponse> packages = packageRepository
                .findByActiveTrueOrderBySortOrderAscIdAsc().stream()
                .filter(pkg -> pkg.getBillingType() != BillingType.TRIAL)
                .map(SubscriptionPackageResponse::from)
                .toList();

        PaymentRequestResponse pending = latestPending(tenantId);
        Notice notice = noticeFor(subscription, currentPackage, pending, locked, inGrace);
        BigDecimal paygAccrued = paygAccrued(tenantId, subscription);
        BigDecimal paygOwed = paygAccrued.add(pendingCommissionBills(tenantId, subscription))
                .setScale(2, RoundingMode.HALF_UP);

        return TenantSubscriptionResponse.builder()
                .tenantId(tenant.getId())
                .tenantName(tenant.getName())
                .packageId(subscription != null ? subscription.getPackageId() : null)
                .packageName(currentPackage != null ? currentPackage.getName() : null)
                .billingType(subscription != null ? subscription.getBillingType() : null)
                .status(subscription != null ? subscription.getStatus() : null)
                .startDate(subscription != null ? subscription.getStartDate() : null)
                .endDate(subscription != null ? subscription.getEndDate() : null)
                .commissionPercent(subscription != null ? subscription.getCommissionPercent() : null)
                .monthlyPrice(subscription != null ? subscription.getMonthlyPrice() : null)
                .locked(locked)
                .inGrace(inGrace)
                .graceDays(graceDays)
                .graceEndsAt(graceEndsAt)
                .daysLeft(daysLeft(subscription, now, locked))
                .lockMessage(locked
                        ? "Your license has expired. Choose a package and pay to continue using Duka."
                        : null)
                .noticeLevel(notice != null ? notice.level() : null)
                .notice(notice != null ? notice.message() : null)
                .packages(packages)
                .pendingRequest(pending)
                .paygAccrued(paygAccrued)
                .paygOwed(paygOwed)
                .build();
    }

    public TenantSubscriptionStatusResponse getStatus(Long tenantId) {
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        SubscriptionPackage currentPackage = packageOf(subscription);
        int graceDays = graceDays(currentPackage);
        LocalDateTime now = LocalDateTime.now();
        boolean locked = subscription != null && subscription.isLockedAt(now, graceDays);
        boolean inGrace = subscription != null && !locked && subscription.isInGraceAt(now, graceDays);
        Notice notice = noticeFor(subscription, currentPackage, latestPending(tenantId), locked, inGrace);

        return TenantSubscriptionStatusResponse.builder()
                .tenantId(tenantId)
                .locked(locked)
                .inGrace(inGrace)
                .graceDays(graceDays)
                .graceEndsAt(graceEndsAt(subscription, graceDays))
                .packageName(currentPackage != null ? currentPackage.getName() : null)
                .billingType(subscription != null ? subscription.getBillingType() : null)
                .status(subscription != null ? subscription.getStatus() : null)
                .endDate(subscription != null ? subscription.getEndDate() : null)
                .daysLeft(daysLeft(subscription, now, locked))
                .commissionPercent(subscription != null ? subscription.getCommissionPercent() : null)
                .message(locked
                        ? "Your license has expired. Choose a package and pay to continue using Duka."
                        : null)
                .noticeLevel(notice != null ? notice.level() : null)
                .notice(notice != null ? notice.message() : null)
                .build();
    }

    @Transactional
    public PaymentRequestResponse createRequest(Long tenantId, Long userId,
                                                PaymentRequestCreateRequest request) {
        SubscriptionPackage pkg = packageRepository.findById(request.getPackageId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Package not found: " + request.getPackageId()));
        if (!pkg.isActive() || pkg.getBillingType() == BillingType.TRIAL) {
            throw new BadRequestException("This package cannot be purchased");
        }
        if (paymentRequestRepository.existsByTenantIdAndStatus(
                tenantId, SubscriptionPaymentRequest.RequestStatus.PENDING)) {
            throw new BadRequestException(
                    "You already have a pending payment request. Wait for the platform to confirm it.");
        }
        Subscription current = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        BigDecimal outstanding = paygOwed(tenantId, current);
        if (current != null && current.getBillingType() == BillingType.COMMISSION
                && outstanding.signum() > 0) {
            boolean billOpen = paymentRequestRepository.existsByTenantIdAndKindAndStatus(
                    tenantId, SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                    SubscriptionPaymentRequest.RequestStatus.PENDING);
            throw new BadRequestException(billOpen
                    ? "You have a pay-as-you-use bill of " + kes(outstanding)
                        + " awaiting platform confirmation. It must be cleared before you can change packages."
                    : "You have " + kes(outstanding)
                        + " of pay-as-you-use charges accrued so far this cycle. Settle it before you can change packages.");
        }
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        String requesterName = userRepository.findByIdAndTenantId(userId, tenantId)
                .map(User::getName)
                .orElse("Owner");
        if (pkg.getBillingType() == BillingType.COMMISSION) {
            return activateCommissionNow(tenant, pkg, userId, requesterName, request.getNote());
        }
        BigDecimal amount = pkg.getBillingType() == BillingType.FIXED && pkg.getPrice() != null
                ? pkg.getPrice()
                : BigDecimal.ZERO;

        SubscriptionPaymentRequest saved = paymentRequestRepository.save(
                SubscriptionPaymentRequest.builder()
                        .tenantId(tenantId)
                        .tenantName(tenant.getName())
                        .packageId(pkg.getId())
                        .packageName(pkg.getName())
                        .amount(amount)
                        .status(SubscriptionPaymentRequest.RequestStatus.PENDING)
                        .kind(SubscriptionPaymentRequest.RequestKind.PACKAGE)
                        .note(request.getNote())
                        .requestedByUserId(userId)
                        .requestedByName(requesterName)
                        .build());
        return toPaymentResponse(saved);
    }

    /**
     * Pay-as-you-use needs no payment or platform approval: the tenant switches
     * on its own and is billed monthly. The switch is recorded as an already
     * approved request so the platform keeps a history of every change.
     */
    private PaymentRequestResponse activateCommissionNow(Tenant tenant, SubscriptionPackage pkg,
                                                         Long userId, String requesterName,
                                                         String note) {
        Subscription subscription = subscriptionRepository.findByTenantId(tenant.getId())
                .orElseGet(() -> Subscription.builder().tenant(tenant).build());
        Map<String, Object> before = new HashMap<>();
        before.put("tenantId", tenant.getId());
        before.put("packageId", subscription.getPackageId());
        before.put("billingType", subscription.getBillingType() != null
                ? subscription.getBillingType().name() : null);
        applyPackage(subscription, pkg);
        Subscription savedSubscription = subscriptionRepository.save(subscription);
        Map<String, Object> after = new HashMap<>();
        after.put("tenantId", tenant.getId());
        after.put("packageId", savedSubscription.getPackageId());
        after.put("packageName", pkg.getName());
        after.put("billingType", savedSubscription.getBillingType() != null
                ? savedSubscription.getBillingType().name() : null);
        after.put("startDate", savedSubscription.getStartDate());
        after.put("endDate", savedSubscription.getEndDate());

        SubscriptionPaymentRequest saved = paymentRequestRepository.save(
                SubscriptionPaymentRequest.builder()
                        .tenantId(tenant.getId())
                        .tenantName(tenant.getName())
                        .packageId(pkg.getId())
                        .packageName(pkg.getName())
                        .amount(BigDecimal.ZERO)
                        .status(SubscriptionPaymentRequest.RequestStatus.APPROVED)
                        .kind(SubscriptionPaymentRequest.RequestKind.PACKAGE)
                        .note(note)
                        .requestedByUserId(userId)
                        .requestedByName(requesterName)
                        .resolvedByName("Switched automatically (no payment required)")
                        .resolvedAt(LocalDateTime.now())
                        .build());
        auditLogService.recordTenantAction("subscription", tenant.getId(), "SWITCH",
                "Switched to " + pkg.getName() + " (pay as you use)", before, after);
        return toPaymentResponse(saved);
    }

    /**
     * Tenant asks to pay the commission accrued so far, so the cycle restarts
     * and the pay-as-you-use balance is cleared once the platform confirms.
     */
    @Transactional
    public PaymentRequestResponse settleAccrued(Long tenantId, Long userId) {
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new BadRequestException(
                        "You are not on the pay-as-you-use package."));
        if (subscription.getBillingType() != BillingType.COMMISSION) {
            throw new BadRequestException("You are not on the pay-as-you-use package.");
        }
        if (paymentRequestRepository.existsByTenantIdAndStatus(
                tenantId, SubscriptionPaymentRequest.RequestStatus.PENDING)) {
            throw new BadRequestException(
                    "You already have a payment awaiting platform confirmation.");
        }
        BigDecimal accrued = paygAccrued(tenantId, subscription);
        if (accrued.signum() <= 0) {
            throw new BadRequestException("There is nothing to settle right now.");
        }
        SubscriptionPackage pkg = packageOf(subscription);
        if (pkg == null) {
            throw new BadRequestException("Your package is no longer available.");
        }
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        String requesterName = userRepository.findByIdAndTenantId(userId, tenantId)
                .map(User::getName)
                .orElse("Owner");
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime settledThrough = subscription.getEndDate() != null
                && subscription.getEndDate().isBefore(now)
                ? subscription.getEndDate() : now;
        SubscriptionPaymentRequest saved = paymentRequestRepository.save(
                SubscriptionPaymentRequest.builder()
                        .tenantId(tenantId)
                        .tenantName(tenant.getName())
                        .packageId(pkg.getId())
                        .packageName(pkg.getName())
                        .amount(accrued)
                        .status(SubscriptionPaymentRequest.RequestStatus.PENDING)
                        .kind(SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL)
                        .billingPeriod(YearMonth.from(subscription.getStartDate()).toString())
                        .periodStart(subscription.getStartDate().toLocalDate())
                        .periodEnd(settledThrough.toLocalDate())
                        .note("Early settlement of pay-as-you-use charges")
                        .requestedByUserId(userId)
                        .requestedByName(requesterName)
                        .build());
        Map<String, Object> after = new HashMap<>();
        after.put("tenantId", tenantId);
        after.put("status", "PENDING");
        after.put("amount", accrued);
        after.put("periodStart", saved.getPeriodStart());
        after.put("periodEnd", saved.getPeriodEnd());
        auditLogService.recordTenantAction("subscription", tenantId, "SETTLE",
                "Settlement requested for " + kes(accrued), Map.of(), after);
        return toPaymentResponse(saved);
    }

    /** Commission accrued in the current, still unbilled cycle. */
    public BigDecimal paygAccrued(Long tenantId, Subscription subscription) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (subscription == null || subscription.getBillingType() != BillingType.COMMISSION
                || subscription.getStartDate() == null) {
            return zero;
        }
        // An open bill already covers every sale up to the end of the cycle.
        if (paymentRequestRepository.existsByTenantIdAndKindAndStatus(
                tenantId, SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                SubscriptionPaymentRequest.RequestStatus.PENDING)) {
            return zero;
        }
        // The billed month never reaches into the following cycle, so sales
        // made during grace are not counted twice.
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime until = subscription.getEndDate() != null
                && !subscription.getEndDate().isAfter(now)
                ? subscription.getEndDate() : now.plusSeconds(1);
        BigDecimal amount = saleRepository.sumPlatformCommission(
                tenantId, subscription.getStartDate(), until);
        BigDecimal gross = amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : zero;
        BigDecimal credit = subscription.getCommissionCredit() != null
                ? subscription.getCommissionCredit() : zero;
        return gross.subtract(credit).max(zero).setScale(2, RoundingMode.HALF_UP);
    }

    /** Everything the tenant owes right now: open bills plus live accrual. */
    public BigDecimal paygOwed(Long tenantId, Subscription subscription) {
        return paygAccrued(tenantId, subscription)
                .add(pendingCommissionBills(tenantId, subscription))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal pendingCommissionBills(Long tenantId, Subscription subscription) {
        BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (subscription == null || subscription.getBillingType() != BillingType.COMMISSION) {
            return zero;
        }
        BigDecimal amount = paymentRequestRepository.sumPendingCommissionBills(tenantId);
        return amount != null ? amount.setScale(2, RoundingMode.HALF_UP) : zero;
    }

    public List<PaymentRequestResponse> listRequests(
            SubscriptionPaymentRequest.RequestStatus status) {
        List<SubscriptionPaymentRequest> requests = status == null
                ? paymentRequestRepository.findAllByOrderByCreatedAtDesc()
                : paymentRequestRepository.findByStatusOrderByCreatedAtDesc(status);
        return requests.stream().map(this::toPaymentResponse).toList();
    }

    @Transactional
    public PaymentRequestResponse approve(Long requestId, Long adminUserId) {
        SubscriptionPaymentRequest request = paymentRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment request not found: " + requestId));
        if (request.getStatus() != SubscriptionPaymentRequest.RequestStatus.PENDING) {
            throw new BadRequestException("This request was already resolved");
        }
        Tenant tenant = tenantRepository.findById(request.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tenant not found: " + request.getTenantId()));

        if (request.getKind() == SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL) {
            applyCommissionBillPayment(request, tenant);
        } else {
            SubscriptionPackage pkg = packageRepository.findById(request.getPackageId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Package not found: " + request.getPackageId()));
            if (!pkg.isActive()) {
                throw new BadRequestException("This package is no longer available");
            }
            Subscription subscription = subscriptionRepository.findByTenantId(tenant.getId())
                    .orElseGet(() -> Subscription.builder().tenant(tenant).build());
            applyPackage(subscription, pkg);
            subscriptionRepository.save(subscription);
        }

        request.setStatus(SubscriptionPaymentRequest.RequestStatus.APPROVED);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByName(adminName(adminUserId));
        SubscriptionPaymentRequest saved = paymentRequestRepository.save(request);
        Map<String, Object> after = new HashMap<>();
        after.put("tenantId", saved.getTenantId());
        after.put("status", "APPROVED");
        after.put("kind", saved.getKind() != null ? saved.getKind().name() : null);
        after.put("packageName", saved.getPackageName());
        after.put("amount", saved.getAmount());
        auditLogService.recordPlatformAction("payment-request", saved.getId(), "APPROVE",
                "Payment of " + kes(saved.getAmount()) + " confirmed for " + saved.getTenantName(),
                Map.of("status", "PENDING"), after);
        return toPaymentResponse(saved);
    }

    @Transactional
    public PaymentRequestResponse reject(Long requestId, Long adminUserId, String note) {
        SubscriptionPaymentRequest request = paymentRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment request not found: " + requestId));
        if (request.getStatus() != SubscriptionPaymentRequest.RequestStatus.PENDING) {
            throw new BadRequestException("This request was already resolved");
        }
        request.setStatus(SubscriptionPaymentRequest.RequestStatus.REJECTED);
        request.setResolvedAt(LocalDateTime.now());
        request.setResolvedByName(adminName(adminUserId));
        if (note != null && !note.isBlank()) {
            request.setNote(note.trim());
        }
        SubscriptionPaymentRequest saved = paymentRequestRepository.save(request);
        Map<String, Object> after = new HashMap<>();
        after.put("tenantId", saved.getTenantId());
        after.put("status", "REJECTED");
        after.put("note", saved.getNote());
        auditLogService.recordPlatformAction("payment-request", saved.getId(), "REJECT",
                "Payment request rejected for " + saved.getTenantName(),
                Map.of("status", "PENDING"), after);
        return toPaymentResponse(saved);
    }

    public List<TenantLicenseResponse> listTenantLicenses() {
        LocalDateTime now = LocalDateTime.now();
        return tenantRepository.findAllByOrderByNameAsc().stream()
                .map(tenant -> {
                    Subscription subscription = subscriptionRepository.findByTenantId(tenant.getId())
                            .orElse(null);
                    SubscriptionPackage pkg = packageOf(subscription);
                    return toLicense(tenant, subscription, pkg, now);
                })
                .toList();
    }

    @Transactional
    public TenantLicenseResponse assignTenantPackage(Long tenantId, TenantPackageUpdateRequest request) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found: " + tenantId));
        SubscriptionPackage pkg = packageRepository.findById(request.getPackageId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Package not found: " + request.getPackageId()));
        if (!pkg.isActive()) {
            throw new BadRequestException("Only active packages can be assigned");
        }
        Subscription subscription = subscriptionRepository.findByTenantId(tenantId)
                .orElseGet(() -> Subscription.builder().tenant(tenant).build());
        Map<String, Object> before = new HashMap<>();
        before.put("packageId", subscription.getPackageId());
        before.put("endDate", subscription.getEndDate());

        // A platform override must not erase unpaid pay-as-you-use money:
        // turn the live accrual into a final pending bill before switching.
        boolean switching = subscription.getPackageId() == null
                || !subscription.getPackageId().equals(pkg.getId());
        if (switching && subscription.getBillingType() == BillingType.COMMISSION
                && subscription.getStartDate() != null) {
            BigDecimal accrued = paygAccrued(tenantId, subscription);
            boolean billOpen = paymentRequestRepository.existsByTenantIdAndKindAndStatus(
                    tenantId, SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL,
                    SubscriptionPaymentRequest.RequestStatus.PENDING);
            if (accrued.signum() > 0 && !billOpen) {
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime until = subscription.getEndDate() != null
                        && subscription.getEndDate().isBefore(now)
                        ? subscription.getEndDate() : now;
                paymentRequestRepository.save(SubscriptionPaymentRequest.builder()
                        .tenantId(tenantId)
                        .tenantName(tenant.getName())
                        .packageId(subscription.getPackageId())
                        .packageName(packageOf(subscription) != null
                                ? packageOf(subscription).getName() : null)
                        .amount(accrued)
                        .status(SubscriptionPaymentRequest.RequestStatus.PENDING)
                        .kind(SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL)
                        .billingPeriod(YearMonth.from(subscription.getStartDate()).toString())
                        .periodStart(subscription.getStartDate().toLocalDate())
                        .periodEnd(until.toLocalDate())
                        .note("Final pay-as-you-use balance before switching to " + pkg.getName())
                        .requestedByName("System (package change)")
                        .build());
            }
        }
        applyPackage(subscription, pkg);
        if (request.getEndDate() != null) {
            subscription.setEndDate(request.getEndDate().atTime(23, 59, 59));
        }
        Subscription saved = subscriptionRepository.save(subscription);
        Map<String, Object> after = new HashMap<>();
        after.put("tenantId", tenantId);
        after.put("packageId", saved.getPackageId());
        after.put("packageName", pkg.getName());
        after.put("billingType", saved.getBillingType() != null ? saved.getBillingType().name() : null);
        after.put("endDate", saved.getEndDate());
        auditLogService.recordPlatformAction("subscription", tenantId, "UPDATE",
                "Package for " + tenant.getName() + " set to " + pkg.getName(), before, after);
        return toLicense(tenant, saved, pkg, LocalDateTime.now());
    }

    public void applyPackage(Subscription subscription, SubscriptionPackage pkg) {
        LocalDateTime now = LocalDateTime.now();
        subscription.setPackageId(pkg.getId());
        subscription.setBillingType(pkg.getBillingType());
        switch (pkg.getBillingType()) {
            case TRIAL -> {
                subscription.setStatus(Subscription.SubscriptionStatus.TRIAL);
                subscription.setPlanType(Subscription.PlanType.TRIAL);
                subscription.setStartDate(now);
                subscription.setEndDate(now.plusDays(
                        pkg.getDurationDays() != null ? pkg.getDurationDays() : 14));
                subscription.setCommissionPercent(null);
            }
            case COMMISSION -> {
                subscription.setStatus(Subscription.SubscriptionStatus.ACTIVE);
                subscription.setPlanType(Subscription.PlanType.BASIC);
                subscription.setStartDate(now);
                subscription.setEndDate(now.plusMonths(1));
                subscription.setCommissionPercent(pkg.getCommissionPercent());
                subscription.setMonthlyPrice(BigDecimal.ZERO);
            }
            case FIXED -> {
                LocalDateTime base = subscription.getStatus() == Subscription.SubscriptionStatus.ACTIVE
                        && subscription.getEndDate() != null
                        && subscription.getEndDate().isAfter(now)
                        ? subscription.getEndDate()
                        : now;
                int months = pkg.getDurationMonths() != null ? pkg.getDurationMonths() : 1;
                subscription.setStatus(Subscription.SubscriptionStatus.ACTIVE);
                subscription.setPlanType(months >= 12 ? Subscription.PlanType.ENTERPRISE
                        : months >= 6 ? Subscription.PlanType.PROFESSIONAL
                        : Subscription.PlanType.BASIC);
                subscription.setStartDate(now);
                subscription.setEndDate(base.plusMonths(months));
                subscription.setCommissionPercent(null);
                subscription.setMonthlyPrice(pkg.getPrice());
            }
        }
    }

    private void applyCommissionBillPayment(SubscriptionPaymentRequest request, Tenant tenant) {
        Subscription subscription = subscriptionRepository.findByTenantId(tenant.getId())
                .orElseThrow(() -> new BadRequestException(
                        "This tenant no longer has a subscription to extend"));
        if (subscription.getBillingType() != BillingType.COMMISSION) {
            return;
        }
        // Restart the cycle from the payment date so days spent locked are not charged.
        LocalDateTime now = LocalDateTime.now();
        subscription.setStartDate(now);
        subscription.setEndDate(now.plusMonths(1));
        subscription.setStatus(Subscription.SubscriptionStatus.ACTIVE);
        subscriptionRepository.save(subscription);
    }

    private Notice noticeFor(Subscription subscription, SubscriptionPackage pkg,
                             PaymentRequestResponse pending, boolean locked, boolean inGrace) {
        if (subscription == null) {
            return null;
        }
        if (locked) {
            return new Notice("danger",
                    "Your license has expired. Choose a package and pay to continue using Duka.");
        }
        if (inGrace) {
            int graceDays = graceDays(pkg);
            LocalDateTime deadline = graceEndsAt(subscription, graceDays);
            long days = deadline != null
                    ? Math.max(1, ChronoUnit.DAYS.between(LocalDateTime.now(), deadline)) : 0;
            String deadlineText = deadline != null
                    ? " Pay by " + dateLabel(deadline) + " (" + days + " day" + (days == 1 ? "" : "s")
                            + " of grace) to keep the account active." : "";
            if (pending != null
                    && pending.getKind() == SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL) {
                return new Notice("warning",
                        "Your monthly pay-as-you-use bill for "
                                + rangeLabel(pending.getPeriodStart(), pending.getPeriodEnd())
                                + " is " + kes(pending.getAmount()) + "." + deadlineText
                                + " The next month starts once it is cleared.");
            }
            return new Notice("warning",
                    subscription.getBillingType() == BillingType.COMMISSION
                            ? "Your billing month ended on " + dateLabel(subscription.getEndDate()) + "."
                                    + deadlineText
                            : "Your license ended on " + dateLabel(subscription.getEndDate())
                                    + "." + deadlineText);
        }
        if (pending != null) {
            if (pending.getKind() == SubscriptionPaymentRequest.RequestKind.COMMISSION_BILL) {
                return new Notice("warning",
                        "Commission for " + rangeLabel(pending.getPeriodStart(), pending.getPeriodEnd())
                                + " is due: " + kes(pending.getAmount())
                                + ". Pay via M-Pesa and the platform will confirm.");
            }
            return new Notice("info",
                    "Your payment request for " + pending.getPackageName()
                            + " is awaiting platform confirmation.");
        }
        if (subscription.getEndDate() != null) {
            long days = ChronoUnit.DAYS.between(LocalDateTime.now(), subscription.getEndDate());
            if (days <= 7) {
                return new Notice("info",
                        "Payment is due on " + dateLabel(subscription.getEndDate())
                                + " (" + Math.max(0, days) + " day" + (days == 1 ? "" : "s") + ").");
            }
        }
        return null;
    }

    private PaymentRequestResponse latestPending(Long tenantId) {
        return paymentRequestRepository
                .findFirstByTenantIdAndStatusOrderByCreatedAtDesc(
                        tenantId, SubscriptionPaymentRequest.RequestStatus.PENDING)
                .map(this::toPaymentResponse)
                .orElse(null);
    }

    private PaymentRequestResponse toPaymentResponse(SubscriptionPaymentRequest request) {
        BillingType billingType = packageRepository.findById(request.getPackageId())
                .map(SubscriptionPackage::getBillingType)
                .orElse(null);
        return PaymentRequestResponse.from(request, billingType);
    }

    private TenantLicenseResponse toLicense(Tenant tenant, Subscription subscription,
                                            SubscriptionPackage pkg, LocalDateTime now) {
        int graceDays = graceDays(pkg);
        boolean locked = subscription != null && subscription.isLockedAt(now, graceDays);
        boolean inGrace = subscription != null && !locked && subscription.isInGraceAt(now, graceDays);
        return TenantLicenseResponse.builder()
                .tenantId(tenant.getId())
                .tenantName(tenant.getName())
                .tenantActive(tenant.isActive())
                .packageId(subscription != null ? subscription.getPackageId() : null)
                .packageName(pkg != null ? pkg.getName() : null)
                .billingType(subscription != null ? subscription.getBillingType() : null)
                .status(subscription != null ? subscription.getStatus() : null)
                .startDate(subscription != null ? subscription.getStartDate() : null)
                .endDate(subscription != null ? subscription.getEndDate() : null)
                .commissionPercent(subscription != null ? subscription.getCommissionPercent() : null)
                .locked(locked)
                .inGrace(inGrace)
                .graceDays(graceDays)
                .daysLeft(daysLeft(subscription, now, locked))
                .paygAccrued(paygAccrued(tenant.getId(), subscription))
                .paygOwed(paygOwed(tenant.getId(), subscription))
                .build();
    }

    private SubscriptionPackage packageOf(Subscription subscription) {
        if (subscription == null || subscription.getPackageId() == null) {
            return null;
        }
        return packageRepository.findById(subscription.getPackageId()).orElse(null);
    }

    public int graceDays(SubscriptionPackage pkg) {
        if (pkg == null || pkg.getGraceDays() == null) {
            return DEFAULT_GRACE_DAYS;
        }
        return Math.max(0, pkg.getGraceDays());
    }

    private LocalDateTime graceEndsAt(Subscription subscription, int graceDays) {
        return subscription != null && subscription.getEndDate() != null
                ? subscription.getEndDate().plusDays(graceDays) : null;
    }

    private Long daysLeft(Subscription subscription, LocalDateTime now, boolean locked) {
        if (subscription == null || locked) {
            return locked ? 0L : null;
        }
        if (subscription.getEndDate() == null) {
            return null;
        }
        return Math.max(0, ChronoUnit.DAYS.between(now, subscription.getEndDate()));
    }

    private String adminName(Long adminUserId) {
        if (adminUserId == null) {
            return "Platform Admin";
        }
        return platformAdminRepository.findById(adminUserId)
                .map(admin -> admin.getName())
                .orElse("Platform Admin");
    }

    private String dateLabel(LocalDateTime date) {
        return date != null ? DATE_LABEL.format(date) : "";
    }

    private String rangeLabel(java.time.LocalDate start, java.time.LocalDate end) {
        if (start == null || end == null) {
            return "the last cycle";
        }
        return DATE_LABEL.format(start) + " to " + DATE_LABEL.format(end.minusDays(1));
    }

    private String kes(BigDecimal amount) {
        BigDecimal value = amount != null ? amount : BigDecimal.ZERO;
        NumberFormat format = NumberFormat.getIntegerInstance(Locale.ENGLISH);
        return "KES " + format.format(value.setScale(0, RoundingMode.HALF_UP));
    }

    private record Notice(String level, String message) {}
}
