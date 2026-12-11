package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.CalendarEventRequest;
import duka.calpectechnologies.co.ke.dto.CalendarEventResponse;
import duka.calpectechnologies.co.ke.entity.CalendarEvent;
import duka.calpectechnologies.co.ke.service.CalendarEventService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/calendar")
public class CalendarEventController {
    
    private final CalendarEventService calendarEventService;
    
    public CalendarEventController(CalendarEventService calendarEventService) {
        this.calendarEventService = calendarEventService;
    }
    
    @GetMapping
    @PreAuthorize("hasPermission(null, 'calendar:view')")
    public ResponseEntity<Page<CalendarEventResponse>> getAllEvents(Pageable pageable) {
        return ResponseEntity.ok(calendarEventService.getAllEvents(pageable));
    }
    
    @GetMapping("/range")
    @PreAuthorize("hasPermission(null, 'calendar:view')")
    public ResponseEntity<List<CalendarEventResponse>> getEventsByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return ResponseEntity.ok(calendarEventService.getEventsByDateRange(start, end));
    }
    
    @GetMapping("/range/type")
    @PreAuthorize("hasPermission(null, 'calendar:view')")
    public ResponseEntity<List<CalendarEventResponse>> getEventsByTypeAndDateRange(
            @RequestParam CalendarEvent.EventType eventType,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end) {
        return ResponseEntity.ok(calendarEventService.getEventsByTypeAndDateRange(eventType, start, end));
    }
    
    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'calendar:view')")
    public ResponseEntity<CalendarEventResponse> getEventById(@PathVariable Long id) {
        return ResponseEntity.ok(calendarEventService.getEventById(id));
    }
    
    @PostMapping
    @PreAuthorize("hasPermission(null, 'calendar:edit')")
    public ResponseEntity<CalendarEventResponse> createEvent(@Valid @RequestBody CalendarEventRequest request) {
        return ResponseEntity.ok(calendarEventService.createEvent(request));
    }
    
    @PutMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'calendar:edit')")
    public ResponseEntity<CalendarEventResponse> updateEvent(
            @PathVariable Long id,
            @Valid @RequestBody CalendarEventRequest request) {
        return ResponseEntity.ok(calendarEventService.updateEvent(id, request));
    }
    
    @DeleteMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'calendar:edit')")
    public ResponseEntity<Void> deleteEvent(@PathVariable Long id) {
        calendarEventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }
}
