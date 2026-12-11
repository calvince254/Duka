package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.dto.CalendarEventRequest;
import duka.calpectechnologies.co.ke.dto.CalendarEventResponse;
import duka.calpectechnologies.co.ke.entity.CalendarEvent;
import duka.calpectechnologies.co.ke.exception.ResourceNotFoundException;
import duka.calpectechnologies.co.ke.repository.CalendarEventRepository;
import duka.calpectechnologies.co.ke.security.TenantContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class CalendarEventService {
    
    private final CalendarEventRepository calendarEventRepository;
    
    public CalendarEventService(CalendarEventRepository calendarEventRepository) {
        this.calendarEventRepository = calendarEventRepository;
    }
    
    public Page<CalendarEventResponse> getAllEvents(Pageable pageable) {
        Long tenantId = TenantContext.getCurrentTenant();
        return calendarEventRepository.findByTenantId(tenantId, pageable)
                .map(this::toResponse);
    }
    
    public List<CalendarEventResponse> getEventsByDateRange(LocalDateTime start, LocalDateTime end) {
        Long tenantId = TenantContext.getCurrentTenant();
        return calendarEventRepository.findByTenantIdAndDateRange(tenantId, start, end)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
    
    public List<CalendarEventResponse> getEventsByTypeAndDateRange(CalendarEvent.EventType eventType,
                                                                    LocalDateTime start,
                                                                    LocalDateTime end) {
        Long tenantId = TenantContext.getCurrentTenant();
        return calendarEventRepository.findByTenantIdAndTypeAndDateRange(tenantId, eventType, start, end)
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }
    
    public CalendarEventResponse getEventById(Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        return calendarEventRepository.findByIdAndTenantId(id, tenantId)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found: " + id));
    }
    
    @Transactional
    public CalendarEventResponse createEvent(CalendarEventRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        
        CalendarEvent event = CalendarEvent.builder()
                .tenantId(tenantId)
                .title(request.getTitle())
                .description(request.getDescription())
                .eventType(request.getEventType())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .allDay(request.isAllDay())
                .reminderTime(request.getReminderTime())
                .color(request.getColor())
                .reminderSent(false)
                .build();
        
        return toResponse(calendarEventRepository.save(event));
    }
    
    @Transactional
    public CalendarEventResponse updateEvent(Long id, CalendarEventRequest request) {
        Long tenantId = TenantContext.getCurrentTenant();
        CalendarEvent event = calendarEventRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found: " + id));
        
        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setEventType(request.getEventType());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setAllDay(request.isAllDay());
        event.setReminderTime(request.getReminderTime());
        event.setColor(request.getColor());
        
        // Reset reminder sent if reminder time changed
        if (request.getReminderTime() != null && !request.getReminderTime().equals(event.getReminderTime())) {
            event.setReminderSent(false);
        }
        
        return toResponse(calendarEventRepository.save(event));
    }
    
    @Transactional
    public void deleteEvent(Long id) {
        Long tenantId = TenantContext.getCurrentTenant();
        CalendarEvent event = calendarEventRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found: " + id));
        calendarEventRepository.delete(event);
    }
    
    public List<CalendarEvent> getPendingReminders() {
        return calendarEventRepository.findAllPendingReminders(LocalDateTime.now());
    }
    
    @Transactional
    public void markReminderSent(Long eventId) {
        CalendarEvent event = calendarEventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Calendar event not found: " + eventId));
        event.setReminderSent(true);
        calendarEventRepository.save(event);
    }
    
    private CalendarEventResponse toResponse(CalendarEvent event) {
        CalendarEventResponse response = new CalendarEventResponse();
        response.setId(event.getId());
        response.setTitle(event.getTitle());
        response.setDescription(event.getDescription());
        response.setEventType(event.getEventType());
        response.setStartTime(event.getStartTime());
        response.setEndTime(event.getEndTime());
        response.setAllDay(event.isAllDay());
        response.setReminderTime(event.getReminderTime());
        response.setReminderSent(event.isReminderSent());
        response.setColor(event.getColor());
        response.setCreatedAt(event.getCreatedAt());
        response.setUpdatedAt(event.getUpdatedAt());
        return response;
    }
}
