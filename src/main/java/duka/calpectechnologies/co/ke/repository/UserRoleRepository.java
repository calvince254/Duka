package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRoleRepository extends JpaRepository<UserRole, Long> {
    
    List<UserRole> findAllByUserId(Long userId);
    
    List<UserRole> findAllByRoleId(Long roleId);
    
    void deleteAllByUserId(Long userId);
    
    void deleteByUserIdAndRoleId(Long userId, Long roleId);
    
    @Query("SELECT ur.roleId FROM UserRole ur WHERE ur.userId = :userId")
    List<Long> findRoleIdsByUserId(@Param("userId") Long userId);
    
    boolean existsByUserIdAndRoleId(Long userId, Long roleId);
}
