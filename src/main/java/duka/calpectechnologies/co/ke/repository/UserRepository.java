package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    
    // Find by email within a specific tenant (bypasses filter for login)
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.tenantId = :tenantId")
    Optional<User> findByEmailAndTenantId(@Param("email") String email, @Param("tenantId") Long tenantId);
    
    // Find by email across all tenants (for login - need to find tenant first)
    @Query("SELECT u FROM User u WHERE u.email = :email AND u.active = true")
    Optional<User> findByEmailAndActiveTrue(@Param("email") String email);

    // Find by email regardless of active state so login can tell a
    // deactivated account apart from an unknown one
    @Query("SELECT u FROM User u WHERE u.email = :email")
    Optional<User> findByEmail(@Param("email") String email);
    
    // Check if email exists in tenant
    @Query("SELECT CASE WHEN COUNT(u) > 0 THEN true ELSE false END FROM User u WHERE u.email = :email AND u.tenantId = :tenantId")
    boolean existsByEmailAndTenantId(@Param("email") String email, @Param("tenantId") Long tenantId);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u WHERE u.verificationToken = :token")
    Optional<User> findByVerificationToken(@Param("token") String token);

    @Query("SELECT u FROM User u WHERE u.resetToken = :token")
    Optional<User> findByResetToken(@Param("token") String token);
    
    // Find all users in a tenant (uses tenant filter)
    List<User> findAllByTenantId(Long tenantId);
    
    // Find user by id and tenant (explicit check)
    @Query("SELECT u FROM User u WHERE u.id = :id AND u.tenantId = :tenantId")
    Optional<User> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);
    
    // Count users by tenant
    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId")
    long countByTenantId(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.active = true AND u.canSell = true")
    long countSellersByTenantId(@Param("tenantId") Long tenantId);

    @Query("SELECT COUNT(u) FROM User u WHERE u.tenantId = :tenantId AND u.active = true AND u.canSell = true AND u.id <> :excludeUserId")
    long countOtherActiveSellers(@Param("tenantId") Long tenantId, @Param("excludeUserId") Long excludeUserId);

    // Public storefront: the owner's photo stands in for a shop logo.
    // Native SQL so the multi-tenant Hibernate filter does not hide it.
    @Query(value = "SELECT u.* FROM users u "
            + "JOIN user_roles ur ON ur.user_id = u.id "
            + "JOIN roles r ON r.id = ur.role_id "
            + "WHERE u.tenant_id = :tenantId AND u.active = 1 AND u.avatar_path IS NOT NULL "
            + "AND r.tenant_id = :tenantId AND r.name = 'OWNER' "
            + "ORDER BY u.id LIMIT 1", nativeQuery = true)
    Optional<User> findOwnerWithAvatar(@Param("tenantId") Long tenantId);
}
