package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {
    
    List<Role> findAllByTenantId(Long tenantId);
    
    @Query("SELECT r FROM Role r WHERE r.id = :id AND r.tenantId = :tenantId")
    Optional<Role> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);
    
    @Query("SELECT r FROM Role r WHERE r.name = :name AND r.tenantId = :tenantId")
    Optional<Role> findByNameAndTenantId(@Param("name") String name, @Param("tenantId") Long tenantId);
    
    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM Role r WHERE r.name = :name AND r.tenantId = :tenantId")
    boolean existsByNameAndTenantId(@Param("name") String name, @Param("tenantId") Long tenantId);
    
    @Query("SELECT r FROM Role r WHERE r.name = 'OWNER' AND r.tenantId = :tenantId AND r.isSystemRole = true")
    Optional<Role> findOwnerRole(@Param("tenantId") Long tenantId);

    List<Role> findAllByName(String name);
}
