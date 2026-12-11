package duka.calpectechnologies.co.ke.controller;

import duka.calpectechnologies.co.ke.dto.DashboardStatsResponse;
import duka.calpectechnologies.co.ke.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    
    private final DashboardService dashboardService;
    
    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }
    
    // The dashboard is open to every signed-in tenant user; module visibility
    // is controlled by each role's permissions, not by the overview itself.
    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsResponse> getDashboardStats() {
        return ResponseEntity.ok(dashboardService.getDashboardStats());
    }
}
