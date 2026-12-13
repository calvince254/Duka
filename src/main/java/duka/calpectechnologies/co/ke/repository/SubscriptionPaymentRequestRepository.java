package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPaymentRequestRepository
        extends JpaRepository<SubscriptionPaymentRequest, Long> {

    List<SubscriptionPaymentRequest> findAllByOrderByCreatedAtDesc();

    List<SubscriptionPaymentRequest> findByStatusOrderByCreatedAtDesc(
            SubscriptionPaymentRequest.RequestStatus status);

    boolean existsByTenantIdAndStatus(Long tenantId, SubscriptionPaymentRequest.RequestStatus status);

    boolean existsByTenantIdAndKindAndStatus(
            Long tenantId, SubscriptionPaymentRequest.RequestKind kind,
            SubscriptionPaymentRequest.RequestStatus status);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM SubscriptionPaymentRequest r " +
           "WHERE r.tenantId = :tenantId AND r.kind = 'COMMISSION_BILL' AND r.status = 'PENDING'")
    BigDecimal sumPendingCommissionBills(@Param("tenantId") Long tenantId);

    Optional<SubscriptionPaymentRequest> findFirstByTenantIdAndStatusOrderByCreatedAtDesc(
            Long tenantId, SubscriptionPaymentRequest.RequestStatus status);

    List<SubscriptionPaymentRequest> findByPackageIdAndStatus(
            Long packageId, SubscriptionPaymentRequest.RequestStatus status);

    List<SubscriptionPaymentRequest> findByPackageIdAndKindAndStatus(
            Long packageId, SubscriptionPaymentRequest.RequestKind kind,
            SubscriptionPaymentRequest.RequestStatus status);

    boolean existsByTenantIdAndKindAndBillingPeriod(
            Long tenantId, SubscriptionPaymentRequest.RequestKind kind, String billingPeriod);

    boolean existsByTenantIdAndKindAndPeriodStart(
            Long tenantId, SubscriptionPaymentRequest.RequestKind kind, LocalDate periodStart);

    boolean existsByTenantIdAndKindAndPeriodStartAndStatusNot(
            Long tenantId, SubscriptionPaymentRequest.RequestKind kind, LocalDate periodStart,
            SubscriptionPaymentRequest.RequestStatus status);

    List<SubscriptionPaymentRequest> findByStatusAndResolvedAtBetweenOrderByResolvedAtDesc(
            SubscriptionPaymentRequest.RequestStatus status,
            java.time.LocalDateTime from, java.time.LocalDateTime to);

    @Query("SELECT r FROM SubscriptionPaymentRequest r " +
           "WHERE r.tenantId = :tenantId AND r.kind = 'COMMISSION_BILL' " +
           "AND r.status = 'PENDING' AND r.periodStart <= :day AND r.periodEnd >= :day " +
           "ORDER BY r.createdAt DESC")
    List<SubscriptionPaymentRequest> findPendingBillsCoveringDay(
            @Param("tenantId") Long tenantId, @Param("day") LocalDate day);
}
