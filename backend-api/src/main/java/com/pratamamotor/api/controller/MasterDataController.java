package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import com.pratamamotor.api.model.AuthModels.UserInfo;
import com.pratamamotor.api.model.InventoryModels.*;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceCatalogDto;
import com.pratamamotor.api.service.InventoryService;
import com.pratamamotor.api.service.ServiceOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/master")
@Tag(name = "Master Data Tersentralisasi", description = "CRUD terpusat untuk Sparepart, Jasa Servis, Mekanik, dan Pengguna")
public class MasterDataController {

    private final InventoryService inventoryService;
    private final ServiceOrderService serviceOrderService;

    public MasterDataController(InventoryService inventoryService, ServiceOrderService serviceOrderService) {
        this.inventoryService = inventoryService;
        this.serviceOrderService = serviceOrderService;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryDto>> categories() {
        return ApiResponse.ok("Daftar kategori sparepart.", inventoryService.getCategories());
    }

    @GetMapping("/spareparts")
    public ApiResponse<List<SparepartDto>> spareparts(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "false") boolean lowStockOnly,
            @RequestParam(defaultValue = "false") boolean activeOnly
    ) {
        return ApiResponse.ok("Master sparepart berhasil dimuat.",
                inventoryService.getSpareparts(search, null, lowStockOnly, activeOnly));
    }

    @PostMapping("/spareparts")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Simpan / ubah data master sparepart")
    public ApiResponse<SparepartDto> saveSparepart(@Valid @RequestBody SaveSparepartRequest request) {
        SparepartDto saved = inventoryService.saveSparepart(request);
        return ApiResponse.ok("Sparepart '" + saved.partName() + "' berhasil disimpan.", saved);
    }

    @GetMapping("/services")
    public ApiResponse<List<ServiceCatalogDto>> services(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return ApiResponse.ok("Master jasa servis berhasil dimuat.", serviceOrderService.getServiceCatalog(activeOnly));
    }

    @PostMapping("/services")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Simpan / ubah data katalog jasa servis")
    public ApiResponse<ServiceCatalogDto> saveService(@Valid @RequestBody SaveServiceCatalogRequest request) {
        ServiceCatalogDto saved = inventoryService.saveServiceCatalog(request);
        return ApiResponse.ok("Jasa servis '" + saved.serviceName() + "' berhasil disimpan.", saved);
    }

    @GetMapping("/mechanics")
    public ApiResponse<List<MechanicDto>> mechanics(@RequestParam(defaultValue = "false") boolean activeOnly) {
        return ApiResponse.ok("Master mekanik berhasil dimuat.", inventoryService.getMechanics(activeOnly));
    }

    @PostMapping("/mechanics")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Simpan / ubah data mekanik bengkel")
    public ApiResponse<MechanicDto> saveMechanic(@Valid @RequestBody SaveMechanicRequest request) {
        MechanicDto saved = inventoryService.saveMechanic(request);
        return ApiResponse.ok("Mekanik '" + saved.fullName() + "' berhasil disimpan.", saved);
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<List<UserInfo>> users() {
        return ApiResponse.ok("Master pengguna sistem.", inventoryService.getUsers());
    }

    @PostMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Simpan / ubah pengguna, hak akses role, atau reset password")
    public ApiResponse<UserInfo> saveUser(@Valid @RequestBody SaveUserRequest request) {
        UserInfo saved = inventoryService.saveUser(request);
        return ApiResponse.ok("Pengguna '" + saved.username() + "' berhasil disimpan.", saved);
    }
}
