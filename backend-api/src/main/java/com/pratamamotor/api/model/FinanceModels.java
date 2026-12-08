package com.pratamamotor.api.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class FinanceModels {

    private FinanceModels() {
    }

    public record MechanicCommissionRow(
            int mechanicId,
            String mechanicCode,
            String mechanicName,
            int totalSpkCount,
            BigDecimal totalLaborRevenue,
            BigDecimal totalCommissionAmount
    ) {}

    public record DailyFinancialRow(
            LocalDate date,
            int transactionCount,
            BigDecimal omzet,
            BigDecimal hppSparepart,
            BigDecimal komisiMekanik,
            BigDecimal labaKotorBersih
    ) {}

    public record FinancialSummaryResponse(
            LocalDate fromDate,
            LocalDate toDate,
            BigDecimal totalOmzet,
            BigDecimal totalHppSparepart,
            BigDecimal totalKomisiMekanik,
            BigDecimal labaKotorBersih,
            BigDecimal piutangTempoAktif,
            long totalTransaksi,
            long totalSpkLunas,
            List<MechanicCommissionRow> mechanicCommissions,
            List<DailyFinancialRow> dailyBreakdown
    ) {}
}
