package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.SubscriptionPaymentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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

    List<SubscriptionPaymentRequest> findByStatusAndResolvedAtBetweenOrderByResolvedAtDesc(
            SubscriptionPaymentRequest.RequestStatus status,
            java.time.LocalDateTime from, java.time.LocalDateTime to);
}
