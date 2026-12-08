package com.pratamamotor.api.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ServiceOrderModels {

    private ServiceOrderModels() {
    }

    public record ServiceCatalogDto(
            int serviceId,
            String serviceCode,
            String serviceName,
            String categoryLabel,
            BigDecimal standardFee,
            BigDecimal mechanicCommissionPct,
            BigDecimal commissionAmount,
            int estimatedMinutes,
            boolean active
    ) {}

    public record ServiceOrderItemDto(
            int spkItemId,
            int spkId,
            String itemType,
            Integer serviceId,
            Integer partId,
            String itemName,
            int qty,
            BigDecimal unitCostPrice,
            BigDecimal unitSellingPrice,
            BigDecimal subtotal,
            BigDecimal commissionAmount
    ) {}

    public record ServiceOrderDto(
            int spkId,
            String spkNumber,
            LocalDateTime orderDate,
            String plateNumber,
            String customerName,
            String customerPhone,
            String motorModel,
            int currentKm,
            int nextServiceKm,
            String complaintNotes,
            int mechanicId,
            String mechanicName,
            String status,
            BigDecimal laborSubtotal,
            BigDecimal partsSubtotal,
            BigDecimal discountAmount,
            BigDecimal grandTotal,
            BigDecimal mechanicCommissionTotal,
            boolean stockDeducted,
            int createdBy,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            LocalDateTime paidAt,
            LocalDateTime updatedAt,
            List<ServiceOrderItemDto> items
    ) {}

    public record SaveSpkItemRequest(
            @NotBlank String itemType,
            Integer serviceId,
            Integer partId,
            @Min(1) int qty,
            BigDecimal unitSellingPrice
    ) {}

    public record SaveSpkRequest(
            Integer spkId,
            @NotBlank(message = "Plat nomor kendaraan wajib diisi") String plateNumber,
            @NotBlank(message = "Nama pelanggan wajib diisi") String customerName,
            String customerPhone,
            @NotBlank(message = "Tipe / model motor wajib diisi") String motorModel,
            int currentKm,
            int nextServiceKm,
            String complaintNotes,
            @NotNull(message = "Mekanik wajib dipilih") Integer mechanicId,
            BigDecimal discountAmount,
            @NotEmpty(message = "Tambahkan minimal 1 jasa atau sparepart") List<SaveSpkItemRequest> items
    ) {}

    public record UpdateSpkStatusRequest(
            @NotBlank(message = "Status target wajib diisi") String status
    ) {}
}
