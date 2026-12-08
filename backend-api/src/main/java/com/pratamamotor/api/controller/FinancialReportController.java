package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.FinanceModels.FinancialSummaryResponse;
import com.pratamamotor.api.service.FinancialReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/finance")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Laporan Keuangan Owner", description = "Omzet, HPP, komisi mekanik, laba kotor bersih, dan piutang tempo")
public class FinancialReportController {

    private final FinancialReportService reportService;

    public FinancialReportController(FinancialReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/report")
    @Operation(summary = "Laporan keuangan periode tanggal dan rekap komisi per mekanik")
    public ApiResponse<FinancialSummaryResponse> report(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        return ApiResponse.ok("Laporan keuangan berhasil disusun.", reportService.getFinancialReport(fromDate, toDate));
    }
}
