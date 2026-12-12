package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.StoreInquiryResponse;
import duka.calpectechnologies.co.ke.dto.StoreInquirySummaryResponse;
import duka.calpectechnologies.co.ke.service.StoreInquiryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inquiries")
@RequiredArgsConstructor
public class StoreInquiryController {

    private final StoreInquiryService inquiryService;

    @GetMapping
    @PreAuthorize("hasPermission(null, 'messaging:view')")
    public ResponseEntity<Page<StoreInquirySummaryResponse>> searchInquiries(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(inquiryService.searchInquiries(status, search, pageable));
    }

    @GetMapping("/unread/count")
    @PreAuthorize("hasPermission(null, 'messaging:view')")
    public ResponseEntity<Long> getUnreadCount() {
        return ResponseEntity.ok(inquiryService.unreadCount());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasPermission(null, 'messaging:view')")
    public ResponseEntity<StoreInquiryResponse> getInquiry(@PathVariable Long id) {
        return ResponseEntity.ok(inquiryService.getInquiry(id));
    }

    @PostMapping("/{id}/read")
    @PreAuthorize("hasPermission(null, 'messaging:view')")
    public ResponseEntity<StoreInquiryResponse> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(inquiryService.markRead(id));
    }
}
