package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.PosModels.*;
import com.pratamamotor.api.service.PosService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/pos")
@Tag(name = "POS Kasir & Piutang", description = "Checkout SPK & penjualan sparepart langsung, piutang tempo, dan tutup shift")
public class PosController {

    private final PosService posService;

    public PosController(PosService posService) {
        this.posService = posService;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Proses checkout pembayaran SPK atau penjualan sparepart langsung")
    public ApiResponse<PosTransactionDto> checkout(@Valid @RequestBody PosCheckoutRequest request) {
        PosTransactionDto tx = posService.processCheckout(request);
        return ApiResponse.ok("Transaksi " + tx.invoiceNumber() + " berhasil dibukukan.", tx);
    }

    @GetMapping("/transactions")
    @Operation(summary = "Riwayat transaksi kasir / daftar piutang tempo aktif")
    public ApiResponse<List<PosTransactionDto>> listTransactions(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "false") boolean onlyReceivables,
            @RequestParam(defaultValue = "200") int limit
    ) {
        return ApiResponse.ok("Daftar transaksi berhasil dimuat.",
                posService.getTransactions(fromDate, toDate, search, onlyReceivables, limit));
    }

    @GetMapping("/transactions/{transactionId}")
    @Operation(summary = "Detail transaksi POS beserta rincian item dan profit")
    public ApiResponse<PosTransactionDto> detail(@PathVariable int transactionId) {
        return ApiResponse.ok("Detail transaksi berhasil dimuat.", posService.getTransactionDetail(transactionId));
    }

    @GetMapping("/transactions/{transactionId}/receivables")
    @Operation(summary = "Riwayat cicilan / pelunasan piutang tempo")
    public ApiResponse<List<ReceivablePaymentDto>> receivableHistory(@PathVariable int transactionId) {
        return ApiResponse.ok("Riwayat pembayaran piutang berhasil dimuat.",
                posService.getReceivablePayments(transactionId));
    }

    @PostMapping("/transactions/{transactionId}/receivables")
    @Operation(summary = "Terima pembayaran cicilan atau pelunasan piutang tempo")
    public ApiResponse<PosTransactionDto> receivePayment(
            @PathVariable int transactionId,
            @Valid @RequestBody ReceivablePaymentRequest request
    ) {
        PosTransactionDto updated = posService.receiveReceivablePayment(transactionId, request);
        return ApiResponse.ok("Pembayaran piutang " + updated.invoiceNumber()
                + " dicatat. Status: " + updated.paymentStatus() + ".", updated);
    }

    @GetMapping("/shifts/preview")
    @Operation(summary = "Pratinjau kalkulasi uang laci dan omzet shift kasir saat ini")
    public ApiResponse<ShiftPreviewDto> previewShift(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime shiftStart,
            @RequestParam(defaultValue = "0") BigDecimal openingCash
    ) {
        return ApiResponse.ok("Pratinjau shift berhasil dihitung.", posService.previewShift(shiftStart, openingCash));
    }

    @PostMapping("/shifts/close")
    @Operation(summary = "Tutup shift kasir dan simpan berita acara selisih kas")
    public ApiResponse<CashierShiftDto> closeShift(@Valid @RequestBody CloseShiftRequest request) {
        CashierShiftDto closed = posService.closeShift(request);
        return ApiResponse.ok("Shift " + closed.shiftCode() + " berhasil ditutup.", closed);
    }

    @GetMapping("/shifts")
    @Operation(summary = "Riwayat penutupan shift kasir")
    public ApiResponse<List<CashierShiftDto>> recentShifts() {
        return ApiResponse.ok("Riwayat shift berhasil dimuat.", posService.getRecentShifts());
    }
}
