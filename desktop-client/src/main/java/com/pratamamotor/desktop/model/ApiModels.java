package com.pratamamotor.desktop.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class ApiModels {

    private ApiModels() {
    }

    public record ApiResponse<T>(boolean success, String message, T data, LocalDateTime timestamp) {}

    public record LoginRequest(String username, String password) {}
    public record UserInfo(int userId, String username, String fullName, String role, boolean active) {}
    public record LoginResponse(String token, String tokenType, long expiresInMs, UserInfo user) {}

    public record DailyRevenuePoint(String dateLabel, BigDecimal omzet, BigDecimal labaKotor) {}
    public record CategorySharePoint(String categoryName, BigDecimal totalSales, int itemCount) {}
    public record SpkQueueRow(
            int spkId, String spkNumber, LocalDateTime orderDate, String plateNumber,
            String customerName, String motorModel, String mechanicName, String complaintNotes,
            String status, BigDecimal grandTotal
    ) {}
    public record LowStockAlertRow(
            int partId, String sku, String partName, String brand,
            int stockQty, int minStockQty, String rackLocation
    ) {}
    public record DashboardSummaryResponse(
            BigDecimal omzetHariIni, BigDecimal labaKotorHariIni,
            long notaHariIniCount, BigDecimal jasaHariIni, BigDecimal partHariIni,
            int mekanikHadirCount, int totalMekanikAktif, int stokMenipisCount,
            long spkMenungguCount, long spkDikerjakanCount, long spkSelesaiCount, long spkLunasHariIniCount,
            BigDecimal piutangTempoAktif,
            List<DailyRevenuePoint> weeklyRevenueChart,
            List<CategorySharePoint> categoryDistribution,
            List<SpkQueueRow> activeSpkQueue,
            List<LowStockAlertRow> lowStockAlerts,
            List<HppPriceHistoryDto> unacknowledgedHppAlerts
    ) {}

    public record MechanicDto(
            int mechanicId, String mechanicCode, String fullName, String specialty,
            String phone, BigDecimal defaultCommissionPct, boolean active
    ) {
        @Override
        public String toString() {
            return mechanicCode + " - " + fullName + " (" + specialty + ")";
        }
    }

    public record AttendanceBoardRow(
            int mechanicId, String mechanicCode, String fullName, String specialty,
            LocalDate attendanceDate, String status, LocalTime checkInTime, LocalTime checkOutTime, String notes
    ) {}
    public record AttendanceUpsertRequest(
            int mechanicId, LocalDate attendanceDate, String status,
            String checkInTime, String checkOutTime, String notes
    ) {}
    public record AttendanceMonthlySummaryRow(
            int mechanicId, String mechanicCode, String fullName,
            int totalHadir, int totalIzin, int totalSakit, int totalAlpa
    ) {}

    public record ServiceCatalogDto(
            int serviceId, String serviceCode, String serviceName, String categoryLabel,
            BigDecimal standardFee, BigDecimal mechanicCommissionPct, BigDecimal commissionAmount,
            int estimatedMinutes, boolean active
    ) {
        @Override
        public String toString() {
            return serviceCode + " - " + serviceName;
        }
    }

    public record ServiceOrderItemDto(
            int spkItemId, int spkId, String itemType, Integer serviceId, Integer partId,
            String itemName, int qty, BigDecimal unitCostPrice, BigDecimal unitSellingPrice,
            BigDecimal subtotal, BigDecimal commissionAmount
    ) {}

    public record ServiceOrderDto(
            int spkId, String spkNumber, LocalDateTime orderDate, String plateNumber,
            String customerName, String customerPhone, String motorModel, int currentKm,
            int nextServiceKm, String complaintNotes, int mechanicId, String mechanicName,
            String status, BigDecimal laborSubtotal, BigDecimal partsSubtotal, BigDecimal discountAmount,
            BigDecimal grandTotal, BigDecimal mechanicCommissionTotal, boolean stockDeducted,
            int createdBy, LocalDateTime startedAt, LocalDateTime completedAt, LocalDateTime paidAt,
            LocalDateTime updatedAt, List<ServiceOrderItemDto> items
    ) {
        @Override
        public String toString() {
            return spkNumber + " | " + plateNumber + " (" + customerName + ")";
        }
    }

    public record SaveSpkItemRequest(String itemType, Integer serviceId, Integer partId, int qty, BigDecimal unitSellingPrice) {}
    public record SaveSpkRequest(
            Integer spkId, String plateNumber, String customerName, String customerPhone,
            String motorModel, int currentKm, int nextServiceKm, String complaintNotes,
            int mechanicId, BigDecimal discountAmount, List<SaveSpkItemRequest> items
    ) {}
    public record UpdateSpkStatusRequest(String status) {}

    public record CategoryDto(int categoryId, String categoryName, String description) {
        @Override
        public String toString() {
            return categoryName;
        }
    }

    public record SparepartDto(
            int partId, int categoryId, String categoryName, String sku, String barcode,
            String partName, String brand, String compatibleMotors,
            BigDecimal purchasePrice, BigDecimal sellingPrice,
            int stockQty, int minStockQty, String rackLocation, boolean active
    ) {
        @Override
        public String toString() {
            return sku + " - " + partName + " (Stok: " + stockQty + ")";
        }
    }

    public record SaveSparepartRequest(
            Integer partId, int categoryId, String sku, String barcode, String partName,
            String brand, String compatibleMotors, BigDecimal purchasePrice, BigDecimal sellingPrice,
            int stockQty, int minStockQty, String rackLocation, boolean active
    ) {}

    public record InboundPurchaseItemRequest(int partId, int qtyReceived, BigDecimal unitCostPrice) {}
    public record InboundPurchaseRequest(
            String invoiceNumber, String supplierName, LocalDate purchaseDate,
            String notes, List<InboundPurchaseItemRequest> items
    ) {}
    public record InboundPurchaseDto(
            int purchaseId, String invoiceNumber, String supplierName, LocalDate purchaseDate,
            BigDecimal totalAmount, String notes, int receivedBy, String receivedByName, LocalDateTime createdAt
    ) {}
    public record StockMovementDto(
            int movementId, int partId, String sku, String partName, String movementType,
            int qtyChange, int qtyBefore, int qtyAfter, BigDecimal unitCostPrice,
            String refNo, String notes, String createdByName, LocalDateTime createdAt
    ) {}

    public record SaveServiceCatalogRequest(
            Integer serviceId, String serviceCode, String serviceName, String categoryLabel,
            BigDecimal standardFee, BigDecimal mechanicCommissionPct, BigDecimal commissionAmount,
            int estimatedMinutes, boolean active
    ) {}

    public record SaveMechanicRequest(
            Integer mechanicId, String mechanicCode, String fullName, String specialty,
            String phone, BigDecimal defaultCommissionPct, boolean active
    ) {}

    public record SaveUserRequest(
            Integer userId, String username, String password, String fullName, String role, boolean active
    ) {}

    public record StockInboundItemRequest(int partId, int qtyReceived, BigDecimal newHpp) {}
    public record StockInboundRequest(
            String invoiceNumber, String supplierName, LocalDate inboundDate,
            String notes, List<StockInboundItemRequest> items
    ) {}
    public record StockInboundDto(
            int inboundId, String invoiceNumber, LocalDate inboundDate, String supplierName,
            int partId, String partCode, String partName, int qtyReceived,
            BigDecimal oldHpp, BigDecimal newHpp, BigDecimal subtotal,
            String notes, String receivedByName, LocalDateTime createdAt
    ) {}
    public record HppPriceHistoryDto(
            int historyId, int partId, String partCode, String partName,
            BigDecimal oldHpp, BigDecimal newHpp, BigDecimal selisihHpp, double selisihPersen,
            String supplierNote, String changedBy, boolean acknowledgedByOwner, LocalDateTime changedAt
    ) {}

    public record PosCartLineRequest(int partId, int qty, BigDecimal unitSellingPrice) {}
    public record UnifiedPosItemRequest(
            String itemType, Integer serviceId, Integer partId,
            String customName, int qty, BigDecimal unitSellingPrice
    ) {}
    public record PosCheckoutRequest(
            Integer spkId, String plateNumber, Integer mechanicId,
            List<UnifiedPosItemRequest> items, List<PosCartLineRequest> cartLines,
            BigDecimal discountAmount, String paymentMethod, BigDecimal cashReceived,
            String customerName, String customerPhone, LocalDate dueDate,
            BigDecimal initialDpAmount, String notes
    ) {}

    public record PosTransactionItemDto(
            int txItemId, int transactionId, String itemType, Integer serviceId, Integer partId,
            String itemName, int qty, BigDecimal unitCostPrice, BigDecimal unitSellingPrice,
            BigDecimal subtotal, BigDecimal commissionAmount, BigDecimal grossProfit
    ) {}

    public record PosTransactionDto(
            int transactionId, String invoiceNumber, LocalDateTime transactionDate,
            Integer spkId, String spkNumber, String plateNumber, String mechanicName, String transactionType,
            int cashierId, String cashierName, String customerName, String customerPhone,
            BigDecimal subtotalAmount, BigDecimal discountAmount, BigDecimal grandTotal,
            String paymentMethod, BigDecimal cashReceived, BigDecimal changeAmount,
            LocalDate dueDate, BigDecimal paidAmount, BigDecimal remainingBalance,
            String paymentStatus, BigDecimal mechanicCommissionTotal, String notes,
            List<PosTransactionItemDto> items
    ) {}

    public record ReceivablePaymentRequest(BigDecimal amountPaid, String paymentMethod, String notes) {}
    public record ReceivablePaymentDto(
            int paymentId, int transactionId, LocalDateTime paymentDate,
            BigDecimal amountPaid, String paymentMethod, int receivedBy, String receivedByName, String notes
    ) {}

    public record ShiftPreviewDto(
            LocalDateTime shiftStart, BigDecimal openingCash, int transactionCount,
            BigDecimal cashSalesTotal, BigDecimal cashTempoPaymentsTotal, BigDecimal expectedCash,
            BigDecimal qrisTotal, BigDecimal debitTotal, BigDecimal tempoReceivablesCreated
    ) {}

    public record CashierShiftDto(
            int shiftId, String shiftCode, int cashierId, String cashierName,
            LocalDateTime shiftStart, LocalDateTime shiftEnd, BigDecimal openingCash,
            BigDecimal expectedCash, BigDecimal actualCash, BigDecimal varianceAmount,
            BigDecimal qrisTotal, BigDecimal debitTotal, BigDecimal tempoTotal,
            int transactionCount, String notes
    ) {}

    public record CloseShiftRequest(
            LocalDateTime shiftStart, BigDecimal openingCash, BigDecimal actualCash, String notes
    ) {}

    public record MechanicCommissionRow(
            int mechanicId, String mechanicCode, String mechanicName,
            int totalSpkCount, BigDecimal totalLaborRevenue, BigDecimal totalCommissionAmount
    ) {}

    public record DailyFinancialRow(
            LocalDate date, int transactionCount, BigDecimal omzet,
            BigDecimal hppSparepart, BigDecimal komisiMekanik, BigDecimal labaKotorBersih
    ) {}

    public record FinancialSummaryResponse(
            LocalDate fromDate, LocalDate toDate,
            BigDecimal totalOmzet, BigDecimal totalHppSparepart, BigDecimal totalKomisiMekanik,
            BigDecimal labaKotorBersih, BigDecimal piutangTempoAktif,
            long totalTransaksi, long totalSpkLunas,
            List<MechanicCommissionRow> mechanicCommissions,
            List<DailyFinancialRow> dailyBreakdown
    ) {}
}
