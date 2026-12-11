package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.PlatformAdminRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlatformAdminRoleRepository extends JpaRepository<PlatformAdminRole, Long> {

    List<PlatformAdminRole> findAllByPlatformAdminId(Long platformAdminId);

    List<PlatformAdminRole> findAllByPlatformRoleId(Long platformRoleId);

    void deleteAllByPlatformAdminId(Long platformAdminId);

    @Query("SELECT par.platformRoleId FROM PlatformAdminRole par WHERE par.platformAdminId = :platformAdminId")
    List<Long> findRoleIdsByPlatformAdminId(@Param("platformAdminId") Long platformAdminId);
}