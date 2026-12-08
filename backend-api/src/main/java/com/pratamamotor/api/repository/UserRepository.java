package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.AuthModels.UserInfo;
import com.pratamamotor.api.model.AuthModels.UserRecord;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepository {

    private final NamedParameterJdbcTemplate jdbc;

    private static final RowMapper<UserRecord> USER_RECORD_MAPPER = (rs, rowNum) -> new UserRecord(
            rs.getInt("user_id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            rs.getString("full_name"),
            rs.getString("role"),
            rs.getBoolean("is_active")
    );

    private static final RowMapper<UserInfo> USER_INFO_MAPPER = (rs, rowNum) -> new UserInfo(
            rs.getInt("user_id"),
            rs.getString("username"),
            rs.getString("full_name"),
            rs.getString("role"),
            rs.getBoolean("is_active")
    );

    public UserRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserRecord> findByUsername(String username) {
        String sql = """
                SELECT user_id, username, password_hash, full_name, role, is_active
                FROM dbo.ms_users
                WHERE LOWER(username) = LOWER(:username)
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("username", username), USER_RECORD_MAPPER);
        return list.stream().findFirst();
    }

    public Optional<UserInfo> findInfoById(int userId) {
        String sql = """
                SELECT user_id, username, full_name, role, is_active
                FROM dbo.ms_users
                WHERE user_id = :userId
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("userId", userId), USER_INFO_MAPPER);
        return list.stream().findFirst();
    }

    public List<UserInfo> findAllUsers() {
        String sql = """
                SELECT user_id, username, full_name, role, is_active
                FROM dbo.ms_users
                ORDER BY user_id ASC
                """;
        return jdbc.query(sql, USER_INFO_MAPPER);
    }

    public int createUser(String username, String passwordHash, String fullName, String role, boolean active) {
        String sql = """
                INSERT INTO dbo.ms_users (username, password_hash, full_name, role, is_active, created_at)
                VALUES (:username, :passwordHash, :fullName, :role, :active, SYSDATETIME())
                """;
        var params = new MapSqlParameterSource()
                .addValue("username", username)
                .addValue("passwordHash", passwordHash)
                .addValue("fullName", fullName)
                .addValue("role", role)
                .addValue("active", active);
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, params, kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void updateUser(int userId, String username, String passwordHashOrNull, String fullName, String role, boolean active) {
        if (passwordHashOrNull != null && !passwordHashOrNull.isBlank()) {
            String sql = """
                    UPDATE dbo.ms_users
                    SET username = :username, password_hash = :passwordHash, full_name = :fullName,
                        role = :role, is_active = :active
                    WHERE user_id = :userId
                    """;
            jdbc.update(sql, new MapSqlParameterSource()
                    .addValue("userId", userId)
                    .addValue("username", username)
                    .addValue("passwordHash", passwordHashOrNull)
                    .addValue("fullName", fullName)
                    .addValue("role", role)
                    .addValue("active", active));
        } else {
            String sql = """
                    UPDATE dbo.ms_users
                    SET username = :username, full_name = :fullName, role = :role, is_active = :active
                    WHERE user_id = :userId
                    """;
            jdbc.update(sql, new MapSqlParameterSource()
                    .addValue("userId", userId)
                    .addValue("username", username)
                    .addValue("fullName", fullName)
                    .addValue("role", role)
                    .addValue("active", active));
        }
    }

    public void insertAuditTrail(String tableName, String recordId, String actionType,
                                 String oldValue, String newValue, Integer userId, String workstationName) {
        String sql = """
                INSERT INTO dbo.log_audit_trail
                    (table_name, record_id, action_type, old_value, new_value, user_id, workstation_name, created_at)
                VALUES
                    (:tableName, :recordId, :actionType, :oldValue, :newValue, :userId, :workstationName, SYSDATETIME())
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("tableName", tableName)
                .addValue("recordId", recordId)
                .addValue("actionType", actionType)
                .addValue("oldValue", oldValue)
                .addValue("newValue", newValue)
                .addValue("userId", userId)
                .addValue("workstationName", workstationName));
    }
}
