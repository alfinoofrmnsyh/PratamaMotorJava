package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.AttendanceModels.*;
import com.pratamamotor.api.repository.AttendanceRepository;
import com.pratamamotor.api.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

@Service
public class AttendanceService {

    private static final Set<String> VALID_STATUSES = Set.of("HADIR", "IZIN", "SAKIT", "ALPA");

    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;

    public AttendanceService(AttendanceRepository attendanceRepository, UserRepository userRepository) {
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
    }

    public List<AttendanceBoardRow> getDailyBoard(LocalDate date) {
        return attendanceRepository.getDailyAttendanceBoard(date != null ? date : LocalDate.now());
    }

    public List<MechanicDto> getPresentMechanicsToday() {
        return attendanceRepository.getPresentMechanicsForDate(LocalDate.now());
    }

    public List<AttendanceMonthlySummaryRow> getMonthlySummary(int year, int month) {
        return attendanceRepository.getMonthlySummary(year, month);
    }

    @Transactional
    public AttendanceBoardRow upsertAttendance(AttendanceUpsertRequest request) {
        String cleanStatus = request.status().trim().toUpperCase();
        if (!VALID_STATUSES.contains(cleanStatus)) {
            throw new BusinessException("Status absensi harus HADIR, IZIN, SAKIT, atau ALPA.");
        }

        MechanicDto mechanic = attendanceRepository.findMechanicById(request.mechanicId())
                .orElseThrow(() -> new BusinessException("Data mekanik tidak ditemukan."));
        if (!mechanic.active()) {
            throw new BusinessException("Mekanik '" + mechanic.fullName() + "' sedang nonaktif.");
        }

        LocalDate targetDate = request.attendanceDate() != null ? request.attendanceDate() : LocalDate.now();
        LocalTime checkIn = parseTimeOrNull(request.checkInTime());
        LocalTime checkOut = parseTimeOrNull(request.checkOutTime());

        if ("HADIR".equals(cleanStatus) && checkIn == null) {
            checkIn = LocalTime.now().withNano(0);
        } else if (!"HADIR".equals(cleanStatus)) {
            checkIn = null;
            checkOut = null;
        }

        int userId = SecurityUtils.currentUserId();
        attendanceRepository.upsertAttendance(
                request.mechanicId(), targetDate, cleanStatus, checkIn, checkOut,
                request.notes() != null ? request.notes().trim() : "", userId);

        userRepository.insertAuditTrail(
                "tr_mechanic_attendance",
                request.mechanicId() + ":" + targetDate,
                "ATTENDANCE_UPDATE",
                "",
                "Mekanik=" + mechanic.fullName() + "; Status=" + cleanStatus,
                userId,
                "API-CLIENT"
        );

        return attendanceRepository.getDailyAttendanceBoard(targetDate).stream()
                .filter(r -> r.mechanicId() == request.mechanicId())
                .findFirst()
                .orElseThrow();
    }

    private LocalTime parseTimeOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return LocalTime.parse(raw.trim());
    }
}
