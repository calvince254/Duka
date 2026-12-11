package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.Permission;
import duka.calpectechnologies.co.ke.entity.PermissionScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface PermissionRepository extends JpaRepository<Permission, Long> {
    
    Optional<Permission> findByKey(String key);
    
    List<Permission> findAllByOrderByModuleAscDisplayOrderAsc();
    
    List<Permission> findByScopeOrderByModuleAscDisplayOrderAsc(PermissionScope scope);
    
    List<Permission> findByScope(PermissionScope scope);
    
    List<Permission> findByModule(String module);
    
    List<Permission> findByKeyIn(Set<String> keys);
    
    List<Permission> findByIdIn(Set<Long> ids);

    boolean existsByKey(String key);
}
