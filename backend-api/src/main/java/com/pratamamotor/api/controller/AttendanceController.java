package com.pratamamotor.api.controller;

import com.pratamamotor.api.model.ApiResponse;
import com.pratamamotor.api.model.AttendanceModels.*;
import com.pratamamotor.api.service.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/attendance")
@Tag(name = "Absensi Mekanik", description = "Check-in/out harian dan rekap kehadiran mekanik")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/daily")
    @Operation(summary = "Daftar absensi mekanik per tanggal (default hari ini)")
    public ApiResponse<List<AttendanceBoardRow>> getDailyBoard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok("Daftar absensi harian berhasil dimuat.", attendanceService.getDailyBoard(date));
    }

    @GetMapping("/present-today")
    @Operation(summary = "Daftar mekanik aktif berstatus HADIR hari ini untuk penugasan SPK")
    public ApiResponse<List<MechanicDto>> getPresentToday() {
        return ApiResponse.ok("Daftar mekanik hadir hari ini.", attendanceService.getPresentMechanicsToday());
    }

    @GetMapping("/monthly-summary")
    @Operation(summary = "Rekapitulasi absensi bulanan mekanik")
    public ApiResponse<List<AttendanceMonthlySummaryRow>> getMonthlySummary(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month
    ) {
        LocalDate now = LocalDate.now();
        int y = year != null ? year : now.getYear();
        int m = month != null ? month : now.getMonthValue();
        return ApiResponse.ok("Rekap bulanan absensi berhasil dimuat.", attendanceService.getMonthlySummary(y, m));
    }

    @PostMapping
    @Operation(summary = "Simpan / perbarui absensi mekanik (HADIR, IZIN, SAKIT, ALPA)")
    public ApiResponse<AttendanceBoardRow> upsert(@Valid @RequestBody AttendanceUpsertRequest request) {
        AttendanceBoardRow row = attendanceService.upsertAttendance(request);
        return ApiResponse.ok("Absensi mekanik " + row.fullName() + " disimpan (" + row.status() + ").", row);
    }
}
