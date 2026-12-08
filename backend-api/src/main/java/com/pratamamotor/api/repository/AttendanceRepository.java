package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.AttendanceModels.AttendanceBoardRow;
import com.pratamamotor.api.model.AttendanceModels.AttendanceMonthlySummaryRow;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AttendanceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    private static final RowMapper<MechanicDto> MECHANIC_MAPPER = (rs, rowNum) -> new MechanicDto(
            rs.getInt("mechanic_id"),
            rs.getString("mechanic_code"),
            rs.getString("full_name"),
            rs.getString("specialty"),
            rs.getString("phone"),
            rs.getBigDecimal("default_commission_pct"),
            rs.getBoolean("is_active")
    );

    public AttendanceRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<MechanicDto> findAllMechanics(boolean activeOnly) {
        String sql = """
                SELECT mechanic_id, mechanic_code, full_name, specialty, phone, default_commission_pct, is_active
                FROM dbo.ms_mechanics
                WHERE (:activeOnly = 0 OR is_active = 1)
                ORDER BY mechanic_code ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("activeOnly", activeOnly ? 1 : 0), MECHANIC_MAPPER);
    }

    public Optional<MechanicDto> findMechanicById(int mechanicId) {
        String sql = """
                SELECT mechanic_id, mechanic_code, full_name, specialty, phone, default_commission_pct, is_active
                FROM dbo.ms_mechanics
                WHERE mechanic_id = :mechanicId
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("mechanicId", mechanicId), MECHANIC_MAPPER);
        return list.stream().findFirst();
    }

    public int createMechanic(String code, String fullName, String specialty, String phone,
                              BigDecimal defaultCommissionPct, boolean active) {
        String sql = """
                INSERT INTO dbo.ms_mechanics
                    (mechanic_code, full_name, specialty, phone, default_commission_pct, is_active, created_at)
                VALUES
                    (:code, :fullName, :specialty, :phone, :commPct, :active, SYSDATETIME())
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("code", code)
                .addValue("fullName", fullName)
                .addValue("specialty", specialty)
                .addValue("phone", phone)
                .addValue("commPct", defaultCommissionPct)
                .addValue("active", active), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void updateMechanic(int mechanicId, String code, String fullName, String specialty, String phone,
                               BigDecimal defaultCommissionPct, boolean active) {
        String sql = """
                UPDATE dbo.ms_mechanics
                SET mechanic_code = :code, full_name = :fullName, specialty = :specialty,
                    phone = :phone, default_commission_pct = :commPct, is_active = :active
                WHERE mechanic_id = :mechanicId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("mechanicId", mechanicId)
                .addValue("code", code)
                .addValue("fullName", fullName)
                .addValue("specialty", specialty)
                .addValue("phone", phone)
                .addValue("commPct", defaultCommissionPct)
                .addValue("active", active));
    }

    public List<AttendanceBoardRow> getDailyAttendanceBoard(LocalDate targetDate) {
        String sql = """
                SELECT m.mechanic_id, m.mechanic_code, m.full_name, m.specialty,
                       :targetDate AS attendance_date,
                       ISNULL(a.status, N'ALPA') AS status,
                       a.check_in_time,
                       a.check_out_time,
                       ISNULL(a.notes, N'') AS notes
                FROM dbo.ms_mechanics m
                LEFT JOIN dbo.tr_mechanic_attendance a
                       ON a.mechanic_id = m.mechanic_id
                      AND a.attendance_date = :targetDate
                WHERE m.is_active = 1
                ORDER BY m.mechanic_code ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("targetDate", targetDate), (rs, rowNum) -> {
            Time inTime = rs.getTime("check_in_time");
            Time outTime = rs.getTime("check_out_time");
            return new AttendanceBoardRow(
                    rs.getInt("mechanic_id"),
                    rs.getString("mechanic_code"),
                    rs.getString("full_name"),
                    rs.getString("specialty"),
                    targetDate,
                    rs.getString("status"),
                    inTime != null ? inTime.toLocalTime() : null,
                    outTime != null ? outTime.toLocalTime() : null,
                    rs.getString("notes")
            );
        });
    }

    public void upsertAttendance(int mechanicId, LocalDate targetDate, String status,
                                 LocalTime checkInTime, LocalTime checkOutTime, String notes, int updatedBy) {
        String sql = """
                MERGE dbo.tr_mechanic_attendance AS target
                USING (SELECT :mechanicId AS mechanic_id, :targetDate AS attendance_date) AS src
                   ON target.mechanic_id = src.mechanic_id AND target.attendance_date = src.attendance_date
                WHEN MATCHED THEN
                    UPDATE SET status = :status,
                               check_in_time = :checkIn,
                               check_out_time = :checkOut,
                               notes = :notes,
                               updated_by = :updatedBy,
                               updated_at = SYSDATETIME()
                WHEN NOT MATCHED THEN
                    INSERT (mechanic_id, attendance_date, status, check_in_time, check_out_time, notes, updated_by, updated_at)
                    VALUES (:mechanicId, :targetDate, :status, :checkIn, :checkOut, :notes, :updatedBy, SYSDATETIME());
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("mechanicId", mechanicId)
                .addValue("targetDate", targetDate)
                .addValue("status", status)
                .addValue("checkIn", checkInTime != null ? Time.valueOf(checkInTime) : null)
                .addValue("checkOut", checkOutTime != null ? Time.valueOf(checkOutTime) : null)
                .addValue("notes", notes != null ? notes : "")
                .addValue("updatedBy", updatedBy));
    }

    public boolean isMechanicPresentOnDate(int mechanicId, LocalDate date) {
        String sql = """
                SELECT COUNT(1)
                FROM dbo.tr_mechanic_attendance a
                INNER JOIN dbo.ms_mechanics m ON m.mechanic_id = a.mechanic_id
                WHERE a.mechanic_id = :mechanicId
                  AND a.attendance_date = :targetDate
                  AND a.status = N'HADIR'
                  AND m.is_active = 1
                """;
        Integer cnt = jdbc.queryForObject(sql, new MapSqlParameterSource()
                .addValue("mechanicId", mechanicId)
                .addValue("targetDate", date), Integer.class);
        return cnt != null && cnt > 0;
    }

    public List<MechanicDto> getPresentMechanicsForDate(LocalDate date) {
        String sql = """
                SELECT m.mechanic_id, m.mechanic_code, m.full_name, m.specialty, m.phone,
                       m.default_commission_pct, m.is_active
                FROM dbo.ms_mechanics m
                INNER JOIN dbo.tr_mechanic_attendance a ON a.mechanic_id = m.mechanic_id
                WHERE m.is_active = 1
                  AND a.attendance_date = :targetDate
                  AND a.status = N'HADIR'
                ORDER BY m.mechanic_code ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("targetDate", date), MECHANIC_MAPPER);
    }

    public List<AttendanceMonthlySummaryRow> getMonthlySummary(int year, int month) {
        String sql = """
                SELECT m.mechanic_id, m.mechanic_code, m.full_name,
                       ISNULL(SUM(CASE WHEN a.status = N'HADIR' THEN 1 ELSE 0 END), 0) AS total_hadir,
                       ISNULL(SUM(CASE WHEN a.status = N'IZIN'  THEN 1 ELSE 0 END), 0) AS total_izin,
                       ISNULL(SUM(CASE WHEN a.status = N'SAKIT' THEN 1 ELSE 0 END), 0) AS total_sakit,
                       ISNULL(SUM(CASE WHEN a.status = N'ALPA'  THEN 1 ELSE 0 END), 0) AS total_alpa
                FROM dbo.ms_mechanics m
                LEFT JOIN dbo.tr_mechanic_attendance a
                       ON a.mechanic_id = m.mechanic_id
                      AND YEAR(a.attendance_date) = :yr
                      AND MONTH(a.attendance_date) = :mo
                WHERE m.is_active = 1
                GROUP BY m.mechanic_id, m.mechanic_code, m.full_name
                ORDER BY m.mechanic_code ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("yr", year)
                .addValue("mo", month), (rs, rowNum) -> new AttendanceMonthlySummaryRow(
                rs.getInt("mechanic_id"),
                rs.getString("mechanic_code"),
                rs.getString("full_name"),
                rs.getInt("total_hadir"),
                rs.getInt("total_izin"),
                rs.getInt("total_sakit"),
                rs.getInt("total_alpa")
        ));
    }
}
