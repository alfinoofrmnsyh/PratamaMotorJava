package com.pratamamotor.api.service;

import com.pratamamotor.api.model.DashboardModels.DashboardSummaryResponse;
import com.pratamamotor.api.repository.DashboardAndReportRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

@Service
public class DashboardService {

    private final DashboardAndReportRepository repository;

    public DashboardService(DashboardAndReportRepository repository) {
        this.repository = repository;
    }

    public DashboardSummaryResponse getTodaySummary() {
        return repository.getDashboardSummary(LocalDate.now());
    }
}
