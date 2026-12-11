package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.PlatformRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlatformRoleRepository extends JpaRepository<PlatformRole, Long> {

    Optional<PlatformRole> findByName(String name);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    List<PlatformRole> findAllByOrderByNameAsc();
}