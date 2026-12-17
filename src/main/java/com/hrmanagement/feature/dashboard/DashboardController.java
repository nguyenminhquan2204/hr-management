package com.hrmanagement.feature.dashboard;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;
import com.hrmanagement.feature.dashboard.dto.DashboardResponse;

import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Endpoints for retrieving dashboard data")
public class DashboardController {

    private final DashboardService dashboardService;

    private final Messages messages;

    public DashboardController(DashboardService dashboardService, Messages messages) {
        this.messages = messages;
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<DashboardResponse>> getDashboard() {
        DashboardResponse response = dashboardService.getDashboard();
        return ResponseEntity.ok(ApiResponse.success(messages.get("success.dashboard.get"), response));
    }
}
