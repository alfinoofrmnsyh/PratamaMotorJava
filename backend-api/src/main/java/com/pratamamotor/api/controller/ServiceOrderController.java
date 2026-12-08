package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.ServiceOrderModels.*;
import com.pratamamotor.api.service.ServiceOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/spk")
@Tag(name = "SPK Servis", description = "Manajemen Surat Perintah Kerja (SPK) bengkel motor")
public class ServiceOrderController {

    private final ServiceOrderService spkService;

    public ServiceOrderController(ServiceOrderService spkService) {
        this.spkService = spkService;
    }

    @GetMapping
    @Operation(summary = "Daftar SPK servis dengan filter status dan pencarian")
    public ApiResponse<List<ServiceOrderDto>> list(
            @RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "120") int limit
    ) {
        return ApiResponse.ok("Daftar SPK berhasil dimuat.", spkService.getServiceOrders(status, search, limit));
    }

    @GetMapping("/ready-to-pay")
    @Operation(summary = "Daftar SPK berstatus SELESAI yang siap dibayar di kasir")
    public ApiResponse<List<ServiceOrderDto>> readyToPay() {
        return ApiResponse.ok("Daftar SPK siap bayar berhasil dimuat.", spkService.getReadyToPaySpks());
    }

    @GetMapping("/{spkId}")
    @Operation(summary = "Detail lengkap SPK beserta item jasa dan sparepart")
    public ApiResponse<ServiceOrderDto> detail(@PathVariable int spkId) {
        return ApiResponse.ok("Detail SPK berhasil dimuat.", spkService.getServiceOrderDetail(spkId));
    }

    @GetMapping("/catalog")
    @Operation(summary = "Katalog jasa servis standar bengkel")
    public ApiResponse<List<ServiceCatalogDto>> catalog(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return ApiResponse.ok("Katalog jasa servis berhasil dimuat.", spkService.getServiceCatalog(activeOnly));
    }

    @PostMapping
    @Operation(summary = "Buat baru atau perbarui SPK Servis secara atomik")
    public ApiResponse<ServiceOrderDto> save(@Valid @RequestBody SaveSpkRequest request) {
        ServiceOrderDto saved = spkService.saveServiceOrder(request);
        String msg = (request.spkId() != null && request.spkId() > 0)
                ? "SPK " + saved.spkNumber() + " berhasil diperbarui."
                : "SPK " + saved.spkNumber() + " berhasil dibuat.";
        return ApiResponse.ok(msg, saved);
    }

    @PatchMapping("/{spkId}/status")
    @Operation(summary = "Ubah status SPK (DIKERJAKAN, SELESAI, atau BATAL)")
    public ApiResponse<ServiceOrderDto> updateStatus(
            @PathVariable int spkId,
            @Valid @RequestBody UpdateSpkStatusRequest request
    ) {
        ServiceOrderDto updated = spkService.transitionStatus(spkId, request.status());
        return ApiResponse.ok("Status SPK " + updated.spkNumber() + " diperbarui menjadi " + updated.status() + ".", updated);
    }
}
