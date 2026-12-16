package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.AiConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiConfigRepository extends JpaRepository<AiConfig, Long> {

    Optional<AiConfig> findFirstByActiveTrueOrderByIdAsc();

    List<AiConfig> findAllByOrderByIdAsc();

    List<AiConfig> findAllByActiveTrue();
}
