package com.pratamamotor.api.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public final class AttendanceModels {

    private AttendanceModels() {
    }

    public record MechanicDto(
            int mechanicId,
            String mechanicCode,
            String fullName,
            String specialty,
            String phone,
            BigDecimal defaultCommissionPct,
            boolean active
    ) {}

    public record AttendanceBoardRow(
            int mechanicId,
            String mechanicCode,
            String fullName,
            String specialty,
            LocalDate attendanceDate,
            String status,
            LocalTime checkInTime,
            LocalTime checkOutTime,
            String notes
    ) {}

    public record AttendanceUpsertRequest(
            @NotNull Integer mechanicId,
            LocalDate attendanceDate,
            @NotBlank(message = "Status absensi wajib diisi") String status,
            String checkInTime,
            String checkOutTime,
            String notes
    ) {}

    public record AttendanceMonthlySummaryRow(
            int mechanicId,
            String mechanicCode,
            String fullName,
            int totalHadir,
            int totalIzin,
            int totalSakit,
            int totalAlpa
    ) {}
}
