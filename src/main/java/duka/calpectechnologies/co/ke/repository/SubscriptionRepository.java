package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.BillingType;
import duka.calpectechnologies.co.ke.entity.Subscription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {
    
    Optional<Subscription> findByTenantId(Long tenantId);
    
    Optional<Subscription> findByTenantIdAndStatus(Long tenantId, Subscription.SubscriptionStatus status);
    
    List<Subscription> findByStatus(Subscription.SubscriptionStatus status);

    List<Subscription> findByPackageId(Long packageId);

    long countByPackageId(Long packageId);

    List<Subscription> findByBillingType(BillingType billingType);
    
    @Query("SELECT s FROM Subscription s WHERE s.status = 'ACTIVE' " +
           "AND s.endDate <= :expirationDate")
    List<Subscription> findExpiringSubscriptions(@Param("expirationDate") LocalDateTime expirationDate);
    
    @Query("SELECT s FROM Subscription s WHERE s.status = 'ACTIVE' AND s.endDate < :now")
    List<Subscription> findExpiredSubscriptions(@Param("now") LocalDateTime now);
    
    Page<Subscription> findByPlanType(Subscription.PlanType planType, Pageable pageable);
    
    @Query("SELECT COUNT(s) FROM Subscription s WHERE s.status = :status")
    long countByStatus(@Param("status") Subscription.SubscriptionStatus status);

    @Query("SELECT COALESCE(SUM(s.monthlyPrice), 0) FROM Subscription s WHERE s.status = 'ACTIVE'")
    BigDecimal sumMonthlyPriceActive();

    @Query("SELECT COUNT(s) FROM Subscription s WHERE s.status = 'ACTIVE' " +
           "AND s.endDate >= :now AND s.endDate <= :soon")
    long countExpiring(@Param("now") LocalDateTime now, @Param("soon") LocalDateTime soon);
    
    @Query("SELECT s.planType, COUNT(s) FROM Subscription s WHERE s.status = 'ACTIVE' GROUP BY s.planType")
    List<Object[]> countActiveByPlanType();
}
