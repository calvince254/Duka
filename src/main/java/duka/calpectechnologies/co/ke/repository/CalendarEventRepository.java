package duka.calpectechnologies.co.ke.repository;

import duka.calpectechnologies.co.ke.entity.CalendarEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CalendarEventRepository extends JpaRepository<CalendarEvent, Long> {
    
    Page<CalendarEvent> findByTenantId(Long tenantId, Pageable pageable);
    
    Optional<CalendarEvent> findByIdAndTenantId(Long id, Long tenantId);
    
    @Query("SELECT ce FROM CalendarEvent ce WHERE ce.tenantId = :tenantId " +
           "AND ce.startTime >= :startDate AND ce.startTime <= :endDate " +
           "ORDER BY ce.startTime ASC")
    List<CalendarEvent> findByTenantIdAndDateRange(@Param("tenantId") Long tenantId,
                                                    @Param("startDate") LocalDateTime startDate,
                                                    @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT ce FROM CalendarEvent ce WHERE ce.tenantId = :tenantId " +
           "AND ce.eventType = :eventType " +
           "AND ce.startTime >= :startDate AND ce.startTime <= :endDate")
    List<CalendarEvent> findByTenantIdAndTypeAndDateRange(@Param("tenantId") Long tenantId,
                                                           @Param("eventType") CalendarEvent.EventType eventType,
                                                           @Param("startDate") LocalDateTime startDate,
                                                           @Param("endDate") LocalDateTime endDate);
    
    List<CalendarEvent> findByTenantIdAndEventType(Long tenantId, CalendarEvent.EventType eventType);
    
    @Query("SELECT ce FROM CalendarEvent ce WHERE ce.tenantId = :tenantId " +
           "AND ce.reminderTime IS NOT NULL " +
           "AND ce.reminderTime <= :now " +
           "AND ce.reminderSent = false")
    List<CalendarEvent> findPendingReminders(@Param("tenantId") Long tenantId,
                                              @Param("now") LocalDateTime now);
    
    @Query("SELECT ce FROM CalendarEvent ce WHERE ce.reminderTime IS NOT NULL " +
           "AND ce.reminderTime <= :now " +
           "AND ce.reminderSent = false")
    List<CalendarEvent> findAllPendingReminders(@Param("now") LocalDateTime now);
}
