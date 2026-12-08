package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.InventoryModels.HppPriceHistoryDto;
import com.pratamamotor.api.service.InboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hpp-history")
@Tag(name = "Audit Perubahan HPP", description = "Log audit dan verifikasi owner atas perubahan harga beli (HPP)")
public class HppHistoryController {

    private final InboundService inboundService;

    public HppHistoryController(InboundService inboundService) {
        this.inboundService = inboundService;
    }

    @GetMapping
    @Operation(summary = "Daftar riwayat perubahan HPP sparepart")
    public ApiResponse<List<HppPriceHistoryDto>> list(
            @RequestParam(defaultValue = "false") boolean unacknowledgedOnly
    ) {
        return ApiResponse.ok("Riwayat perubahan HPP berhasil dimuat.", inboundService.getHppHistory(unacknowledgedOnly));
    }

    @PatchMapping("/{historyId}/acknowledge")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Tandai perubahan HPP sudah dicek oleh Owner (ADMIN)")
    public ApiResponse<Void> acknowledge(@PathVariable int historyId) {
        inboundService.acknowledgeHppChange(historyId);
        return ApiResponse.ok("Perubahan HPP telah ditandai sudah dicek.", null);
    }
}
