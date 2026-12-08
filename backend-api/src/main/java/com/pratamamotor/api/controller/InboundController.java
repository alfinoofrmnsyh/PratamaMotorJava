package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.InventoryModels.StockInboundDto;
import com.pratamamotor.api.model.InventoryModels.StockInboundRequest;
import com.pratamamotor.api.service.InboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inbound")
@Tag(name = "Barang Masuk (Restock)", description = "Penerimaan stok supplier dan pembaruan HPP atomik")
public class InboundController {

    private final InboundService inboundService;

    public InboundController(InboundService inboundService) {
        this.inboundService = inboundService;
    }

    @GetMapping
    @Operation(summary = "Daftar riwayat penerimaan barang masuk supplier")
    public ApiResponse<List<StockInboundDto>> list() {
        return ApiResponse.ok("Riwayat barang masuk berhasil dimuat.", inboundService.getRecentInbounds());
    }

    @PostMapping
    @Operation(summary = "Simpan penerimaan barang masuk, tambah stok atomik, dan catat perubahan HPP")
    public ApiResponse<List<StockInboundDto>> create(@Valid @RequestBody StockInboundRequest request) {
        List<StockInboundDto> saved = inboundService.recordStockInbound(request);
        return ApiResponse.ok("Barang masuk faktur " + request.invoiceNumber().toUpperCase() + " berhasil disimpan.", saved);
    }
}
