package com.pratamamotor.api.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class DashboardModels {

    private DashboardModels() {
    }

    public record DailyRevenuePoint(
            String dateLabel,
            BigDecimal omzet,
            BigDecimal labaKotor
    ) {}

    public record CategorySharePoint(
            String categoryName,
            BigDecimal totalSales,
            int itemCount
    ) {}

    public record SpkQueueRow(
            int spkId,
            String spkNumber,
            LocalDateTime orderDate,
            String plateNumber,
            String customerName,
            String motorModel,
            String mechanicName,
            String complaintNotes,
            String status,
            BigDecimal grandTotal
    ) {}

    public record LowStockAlertRow(
            int partId,
            String sku,
            String partName,
            String brand,
            int stockQty,
            int minStockQty,
            String rackLocation
    ) {}

    public record DashboardSummaryResponse(
            BigDecimal omzetHariIni,
            BigDecimal labaKotorHariIni,
            long notaHariIniCount,
            BigDecimal jasaHariIni,
            BigDecimal partHariIni,
            int mekanikHadirCount,
            int totalMekanikAktif,
            int stokMenipisCount,
            long spkMenungguCount,
            long spkDikerjakanCount,
            long spkSelesaiCount,
            long spkLunasHariIniCount,
            BigDecimal piutangTempoAktif,
            List<DailyRevenuePoint> weeklyRevenueChart,
            List<CategorySharePoint> categoryDistribution,
            List<SpkQueueRow> activeSpkQueue,
            List<LowStockAlertRow> lowStockAlerts,
            List<InventoryModels.HppPriceHistoryDto> unacknowledgedHppAlerts
    ) {}
}
