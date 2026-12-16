package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.AiConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface AiConversationRepository extends JpaRepository<AiConversation, Long> {

    Optional<AiConversation> findFirstByPublicIdAndScope(String publicId, String scope);

    Optional<AiConversation> findFirstByScopeAndTenantIdAndUserIdAndStatusOrderByLastActivityAtDesc(
            String scope, Long tenantId, Long userId, String status);

    @Modifying
    @Query("UPDATE AiConversation c SET c.status = 'CLOSED', c.closeReason = 'INACTIVITY', "
            + "c.closedAt = :now WHERE c.status = 'OPEN' AND c.lastActivityAt < :cutoff")
    int closeStale(@Param("cutoff") LocalDateTime cutoff, @Param("now") LocalDateTime now);
}
