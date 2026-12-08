package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.model.FinanceModels.FinancialSummaryResponse;
import com.pratamamotor.api.repository.DashboardAndReportRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class FinancialReportService {

    private final DashboardAndReportRepository repository;

    public FinancialReportService(DashboardAndReportRepository repository) {
        this.repository = repository;
    }

    public FinancialSummaryResponse getFinancialReport(LocalDate fromDate, LocalDate toDate) {
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now();
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.withDayOfMonth(1);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new BusinessException("Tanggal awal tidak boleh melebihi tanggal akhir.");
        }
        return repository.getFinancialReport(effectiveFrom, effectiveTo);
    }
}
