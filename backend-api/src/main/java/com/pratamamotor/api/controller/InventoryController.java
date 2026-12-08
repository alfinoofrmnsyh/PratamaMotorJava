package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import com.pratamamotor.api.model.AuthModels.UserInfo;
import com.pratamamotor.api.model.InventoryModels.*;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceCatalogDto;
import com.pratamamotor.api.service.InventoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
@Tag(name = "Inventaris & Master Data", description = "Sparepart, barang masuk HPP, katalog jasa, mekanik, dan pengguna")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryDto>> categories() {
        return ApiResponse.ok("Daftar kategori sparepart.", inventoryService.getCategories());
    }

    @GetMapping("/spareparts")
    public ApiResponse<List<SparepartDto>> spareparts(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(defaultValue = "true") boolean activeOnly
    ) {
        return ApiResponse.ok("Daftar sparepart berhasil dimuat.",
                inventoryService.getSpareparts(search, categoryId, lowStockOnly, activeOnly));
    }

    @GetMapping("/spareparts/lookup")
    @Operation(summary = "Cari cepat sparepart berdasarkan barcode atau SKU")
    public ApiResponse<SparepartDto> lookup(@RequestParam String code) {
        return ApiResponse.ok("Sparepart ditemukan.", inventoryService.findByBarcodeOrSku(code));
    }

    @PostMapping("/spareparts")
    public ApiResponse<SparepartDto> saveSparepart(@Valid @RequestBody SaveSparepartRequest request) {
        SparepartDto saved = inventoryService.saveSparepart(request);
        return ApiResponse.ok("Data sparepart '" + saved.partName() + "' berhasil disimpan.", saved);
    }

    @PostMapping("/inbound")
    @Operation(summary = "Catat penerimaan barang masuk supplier dan perbarui stok serta HPP")
    public ApiResponse<InboundPurchaseDto> inbound(@Valid @RequestBody InboundPurchaseRequest request) {
        InboundPurchaseDto saved = inventoryService.recordInboundPurchase(request);
        return ApiResponse.ok("Barang masuk faktur " + saved.invoiceNumber() + " berhasil dicatat.", saved);
    }

    @GetMapping("/inbound")
    public ApiResponse<List<InboundPurchaseDto>> recentPurchases() {
        return ApiResponse.ok("Riwayat pembelian barang masuk.", inventoryService.getRecentPurchases());
    }

    @GetMapping("/movements")
    public ApiResponse<List<StockMovementDto>> stockMovements() {
        return ApiResponse.ok("Riwayat mutasi stok sparepart.", inventoryService.getRecentStockMovements());
    }

    @PostMapping("/service-catalog")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<ServiceCatalogDto> saveServiceCatalog(@Valid @RequestBody SaveServiceCatalogRequest request) {
        ServiceCatalogDto saved = inventoryService.saveServiceCatalog(request);
        return ApiResponse.ok("Data jasa servis '" + saved.serviceName() + "' berhasil disimpan.", saved);
    }

    @GetMapping("/mechanics")
    public ApiResponse<List<MechanicDto>> mechanics(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return ApiResponse.ok("Daftar mekanik bengkel.", inventoryService.getMechanics(activeOnly));
    }

    @PostMapping("/mechanics")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<MechanicDto> saveMechanic(@Valid @RequestBody SaveMechanicRequest request) {
        MechanicDto saved = inventoryService.saveMechanic(request);
        return ApiResponse.ok("Data mekanik '" + saved.fullName() + "' berhasil disimpan.", saved);
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<UserInfo>> users() {
        return ApiResponse.ok("Daftar pengguna sistem.", inventoryService.getUsers());
    }

    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<UserInfo> saveUser(@Valid @RequestBody SaveUserRequest request) {
        UserInfo saved = inventoryService.saveUser(request);
        return ApiResponse.ok("Data pengguna '" + saved.username() + "' berhasil disimpan.", saved);
    }
}
