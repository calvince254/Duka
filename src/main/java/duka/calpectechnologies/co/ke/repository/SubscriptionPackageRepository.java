package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.SubscriptionPackage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionPackageRepository extends JpaRepository<SubscriptionPackage, Long> {

    List<SubscriptionPackage> findAllByOrderBySortOrderAscIdAsc();

    List<SubscriptionPackage> findByActiveTrueOrderBySortOrderAscIdAsc();

    Optional<SubscriptionPackage> findFirstByCodeAndActiveTrue(String code);

    Optional<SubscriptionPackage> findByCode(String code);
}
