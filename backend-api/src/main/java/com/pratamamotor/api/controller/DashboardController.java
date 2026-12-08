package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.DashboardModels.DashboardSummaryResponse;
import com.pratamamotor.api.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "KPI harian, antrean SPK, grafik omzet, dan peringatan stok minimum")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    @Operation(summary = "Ringkasan KPI dashboard bengkel hari ini")
    public ApiResponse<DashboardSummaryResponse> getSummary() {
        return ApiResponse.ok("Data dashboard berhasil dimuat.", dashboardService.getTodaySummary());
    }
}
