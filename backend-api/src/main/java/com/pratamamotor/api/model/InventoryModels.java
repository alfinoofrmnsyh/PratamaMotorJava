package com.pratamamotor.api.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class InventoryModels {

    private InventoryModels() {
    }

    public record CategoryDto(
            int categoryId,
            String categoryName,
            String description
    ) {}

    public record SparepartDto(
            int partId,
            int categoryId,
            String categoryName,
            String sku,
            String barcode,
            String partName,
            String brand,
            String compatibleMotors,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            int stockQty,
            int minStockQty,
            String rackLocation,
            boolean active
    ) {}

    public record SaveSparepartRequest(
            Integer partId,
            @NotNull Integer categoryId,
            @NotBlank String sku,
            String barcode,
            @NotBlank String partName,
            String brand,
            String compatibleMotors,
            @NotNull @DecimalMin("0") BigDecimal purchasePrice,
            @NotNull @DecimalMin("0") BigDecimal sellingPrice,
            @Min(0) int stockQty,
            @Min(0) int minStockQty,
            String rackLocation,
            Boolean active
    ) {}

    public record InboundPurchaseItemRequest(
            @NotNull Integer partId,
            @Min(1) int qtyReceived,
            @NotNull @DecimalMin("0") BigDecimal unitCostPrice
    ) {}

    public record InboundPurchaseRequest(
            @NotBlank(message = "Nomor faktur supplier wajib diisi") String invoiceNumber,
            @NotBlank(message = "Nama supplier wajib diisi") String supplierName,
            LocalDate purchaseDate,
            String notes,
            @NotEmpty(message = "Daftar item barang masuk tidak boleh kosong") List<InboundPurchaseItemRequest> items
    ) {}

    public record InboundPurchaseDto(
            int purchaseId,
            String invoiceNumber,
            String supplierName,
            LocalDate purchaseDate,
            BigDecimal totalAmount,
            String notes,
            int receivedBy,
            String receivedByName,
            LocalDateTime createdAt
    ) {}

    public record StockMovementDto(
            int movementId,
            int partId,
            String sku,
            String partName,
            String movementType,
            int qtyChange,
            int qtyBefore,
            int qtyAfter,
            BigDecimal unitCostPrice,
            String refNo,
            String notes,
            String createdByName,
            LocalDateTime createdAt
    ) {}

    public record SaveServiceCatalogRequest(
            Integer serviceId,
            @NotBlank String serviceCode,
            @NotBlank String serviceName,
            @NotBlank String categoryLabel,
            @NotNull @DecimalMin("0") BigDecimal standardFee,
            @NotNull @DecimalMin("0") BigDecimal mechanicCommissionPct,
            BigDecimal commissionAmount,
            @Min(1) int estimatedMinutes,
            Boolean active
    ) {}

    public record SaveMechanicRequest(
            Integer mechanicId,
            @NotBlank String mechanicCode,
            @NotBlank String fullName,
            @NotBlank String specialty,
            String phone,
            @NotNull @DecimalMin("0") BigDecimal defaultCommissionPct,
            Boolean active
    ) {}

    public record SaveUserRequest(
            Integer userId,
            @NotBlank String username,
            String password,
            @NotBlank String fullName,
            @NotBlank String role,
            Boolean active
    ) {}

    public record StockInboundItemRequest(
            @NotNull Integer partId,
            @Min(1) int qtyReceived,
            @NotNull @DecimalMin("0") BigDecimal newHpp
    ) {}

    public record StockInboundRequest(
            @NotBlank(message = "Nomor faktur/nota supplier wajib diisi") String invoiceNumber,
            @NotBlank(message = "Nama supplier wajib diisi") String supplierName,
            LocalDate inboundDate,
            String notes,
            @NotEmpty(message = "Tambahkan minimal 1 item sparepart") List<StockInboundItemRequest> items
    ) {}

    public record StockInboundDto(
            int inboundId,
            String invoiceNumber,
            LocalDate inboundDate,
            String supplierName,
            int partId,
            String partCode,
            String partName,
            int qtyReceived,
            BigDecimal oldHpp,
            BigDecimal newHpp,
            BigDecimal subtotal,
            String notes,
            String receivedByName,
            LocalDateTime createdAt
    ) {}

    public record HppPriceHistoryDto(
            int historyId,
            int partId,
            String partCode,
            String partName,
            BigDecimal oldHpp,
            BigDecimal newHpp,
            BigDecimal selisihHpp,
            double selisihPersen,
            String supplierNote,
            String changedBy,
            boolean acknowledgedByOwner,
            LocalDateTime changedAt
    ) {}
}
