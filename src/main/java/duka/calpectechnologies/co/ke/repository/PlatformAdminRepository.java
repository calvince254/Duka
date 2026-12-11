package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.PlatformAdmin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformAdminRepository extends JpaRepository<PlatformAdmin, Long> {
    
    Optional<PlatformAdmin> findByEmail(String email);

    @Query("SELECT a FROM PlatformAdmin a WHERE a.resetToken = :token")
    Optional<PlatformAdmin> findByResetToken(@Param("token") String token);

    boolean existsByEmail(String email);
}