package com.pratamamotor.api.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class PosModels {

    private PosModels() {
    }

    public record PosCartLineRequest(
            @NotNull Integer partId,
            @Min(1) int qty,
            BigDecimal unitSellingPrice
    ) {}

    public record UnifiedPosItemRequest(
            @NotBlank String itemType, // SERVICE atau PART
            Integer serviceId,
            Integer partId,
            String customName,
            @Min(1) int qty,
            BigDecimal unitSellingPrice
    ) {}

    public record PosCheckoutRequest(
            Integer spkId,
            String plateNumber,
            Integer mechanicId,
            List<UnifiedPosItemRequest> items,
            List<PosCartLineRequest> cartLines,
            BigDecimal discountAmount,
            @NotBlank(message = "Metode pembayaran wajib dipilih") String paymentMethod,
            BigDecimal cashReceived,
            String customerName,
            String customerPhone,
            LocalDate dueDate,
            BigDecimal initialDpAmount,
            String notes
    ) {}

    public record PosTransactionItemDto(
            int txItemId,
            int transactionId,
            String itemType,
            Integer serviceId,
            Integer partId,
            String itemName,
            int qty,
            BigDecimal unitCostPrice,
            BigDecimal unitSellingPrice,
            BigDecimal subtotal,
            BigDecimal commissionAmount,
            BigDecimal grossProfit
    ) {}

    public record PosTransactionDto(
            int transactionId,
            String invoiceNumber,
            LocalDateTime transactionDate,
            Integer spkId,
            String spkNumber,
            String plateNumber,
            String mechanicName,
            String transactionType,
            int cashierId,
            String cashierName,
            String customerName,
            String customerPhone,
            BigDecimal subtotalAmount,
            BigDecimal discountAmount,
            BigDecimal grandTotal,
            String paymentMethod,
            BigDecimal cashReceived,
            BigDecimal changeAmount,
            LocalDate dueDate,
            BigDecimal paidAmount,
            BigDecimal remainingBalance,
            String paymentStatus,
            BigDecimal mechanicCommissionTotal,
            String notes,
            List<PosTransactionItemDto> items
    ) {}

    public record ReceivablePaymentRequest(
            @NotNull @DecimalMin(value = "1", message = "Nominal bayar harus lebih dari 0") BigDecimal amountPaid,
            @NotBlank String paymentMethod,
            String notes
    ) {}

    public record ReceivablePaymentDto(
            int paymentId,
            int transactionId,
            LocalDateTime paymentDate,
            BigDecimal amountPaid,
            String paymentMethod,
            int receivedBy,
            String receivedByName,
            String notes
    ) {}

    public record ShiftPreviewDto(
            LocalDateTime shiftStart,
            BigDecimal openingCash,
            int transactionCount,
            BigDecimal cashSalesTotal,
            BigDecimal cashTempoPaymentsTotal,
            BigDecimal expectedCash,
            BigDecimal qrisTotal,
            BigDecimal debitTotal,
            BigDecimal tempoReceivablesCreated
    ) {}

    public record CashierShiftDto(
            int shiftId,
            String shiftCode,
            int cashierId,
            String cashierName,
            LocalDateTime shiftStart,
            LocalDateTime shiftEnd,
            BigDecimal openingCash,
            BigDecimal expectedCash,
            BigDecimal actualCash,
            BigDecimal varianceAmount,
            BigDecimal qrisTotal,
            BigDecimal debitTotal,
            BigDecimal tempoTotal,
            int transactionCount,
            String notes
    ) {}

    public record CloseShiftRequest(
            @NotNull LocalDateTime shiftStart,
            @NotNull BigDecimal openingCash,
            @NotNull BigDecimal actualCash,
            String notes
    ) {}
}
