package com.pratamamotor.api.config;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Migrasi skema otomatis saat startup untuk tabel Barang Masuk dan Audit Perubahan HPP.
 */
@Component
public class SchemaInitializer {

    private final JdbcTemplate jdbcTemplate;

    public SchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureInboundAndHppTables() {
        jdbcTemplate.execute("""
                IF OBJECT_ID(N'dbo.tr_stock_inbound', N'U') IS NULL
                BEGIN
                    CREATE TABLE dbo.tr_stock_inbound (
                        inbound_id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                        invoice_number NVARCHAR(50) NOT NULL,
                        inbound_date DATE NOT NULL,
                        supplier_name NVARCHAR(120) NOT NULL,
                        part_id INT NOT NULL,
                        part_code NVARCHAR(40) NOT NULL,
                        part_name NVARCHAR(150) NOT NULL,
                        qty_received INT NOT NULL,
                        old_hpp DECIMAL(18,2) NOT NULL,
                        new_hpp DECIMAL(18,2) NOT NULL,
                        subtotal DECIMAL(18,2) NOT NULL,
                        notes NVARCHAR(300) NULL,
                        received_by INT NOT NULL,
                        created_at DATETIME2 NOT NULL DEFAULT SYSDATETIME()
                    );
                END
                """);

        jdbcTemplate.execute("""
                IF OBJECT_ID(N'dbo.tr_hpp_price_history', N'U') IS NULL
                BEGIN
                    CREATE TABLE dbo.tr_hpp_price_history (
                        history_id INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
                        part_id INT NOT NULL,
                        part_code NVARCHAR(40) NOT NULL,
                        part_name NVARCHAR(150) NOT NULL,
                        old_hpp DECIMAL(18,2) NOT NULL,
                        new_hpp DECIMAL(18,2) NOT NULL,
                        selisih_hpp DECIMAL(18,2) NOT NULL,
                        supplier_note NVARCHAR(300) NULL,
                        changed_by NVARCHAR(100) NOT NULL,
                        is_acknowledged_by_owner BIT NOT NULL DEFAULT 0,
                        changed_at DATETIME2 NOT NULL DEFAULT SYSDATETIME()
                    );
                END
                """);
    }
}
