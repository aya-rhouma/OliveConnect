package isims.oliveconnect.controller;

import isims.oliveconnect.dto.DashboardIndicatorsDto;
import isims.oliveconnect.service.DashboardService;
import org.springframework.security.access.prepost.PreAuthorize;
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

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','COLLECTION_MANAGER','LOGISTICS_MANAGER')")
    public DashboardIndicatorsDto indicators() {
        return dashboardService.indicators();
    }
}
