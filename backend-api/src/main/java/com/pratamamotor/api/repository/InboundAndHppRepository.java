package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.InventoryModels.HppPriceHistoryDto;
import com.pratamamotor.api.model.InventoryModels.StockInboundDto;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Repository
public class InboundAndHppRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public InboundAndHppRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insertStockInbound(
            String invoiceNumber, LocalDate inboundDate, String supplierName,
            int partId, String partCode, String partName, int qtyReceived,
            BigDecimal oldHpp, BigDecimal newHpp, BigDecimal subtotal,
            String notes, int receivedBy
    ) {
        String sql = """
                INSERT INTO dbo.tr_stock_inbound
                    (invoice_number, inbound_date, supplier_name, part_id, part_code, part_name,
                     qty_received, old_hpp, new_hpp, subtotal, notes, received_by, created_at)
                VALUES
                    (:invNo, :inDate, :supplier, :partId, :partCode, :partName,
                     :qty, :oldHpp, :newHpp, :subtotal, :notes, :uid, SYSDATETIME())
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("invNo", invoiceNumber)
                .addValue("inDate", inboundDate)
                .addValue("supplier", supplierName)
                .addValue("partId", partId)
                .addValue("partCode", partCode)
                .addValue("partName", partName)
                .addValue("qty", qtyReceived)
                .addValue("oldHpp", oldHpp)
                .addValue("newHpp", newHpp)
                .addValue("subtotal", subtotal)
                .addValue("notes", notes != null ? notes : "")
                .addValue("uid", receivedBy));
    }

    public List<StockInboundDto> findRecentInbounds(int limit) {
        String sql = """
                SELECT TOP (:limit)
                       i.inbound_id, i.invoice_number, i.inbound_date, i.supplier_name,
                       i.part_id, i.part_code, i.part_name, i.qty_received,
                       i.old_hpp, i.new_hpp, i.subtotal, ISNULL(i.notes, N'') AS notes,
                       ISNULL(u.full_name, N'Sistem') AS received_by_name, i.created_at
                FROM dbo.tr_stock_inbound i
                LEFT JOIN dbo.ms_users u ON u.user_id = i.received_by
                ORDER BY i.created_at DESC, i.inbound_id DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new StockInboundDto(
                rs.getInt("inbound_id"),
                rs.getString("invoice_number"),
                rs.getDate("inbound_date").toLocalDate(),
                rs.getString("supplier_name"),
                rs.getInt("part_id"),
                rs.getString("part_code"),
                rs.getString("part_name"),
                rs.getInt("qty_received"),
                rs.getBigDecimal("old_hpp"),
                rs.getBigDecimal("new_hpp"),
                rs.getBigDecimal("subtotal"),
                rs.getString("notes"),
                rs.getString("received_by_name"),
                rs.getTimestamp("created_at").toLocalDateTime()
        ));
    }

    public void insertHppPriceHistory(
            int partId, String partCode, String partName,
            BigDecimal oldHpp, BigDecimal newHpp, String supplierNote, String changedBy
    ) {
        BigDecimal selisih = newHpp.subtract(oldHpp);
        String sql = """
                INSERT INTO dbo.tr_hpp_price_history
                    (part_id, part_code, part_name, old_hpp, new_hpp, selisih_hpp,
                     supplier_note, changed_by, is_acknowledged_by_owner, changed_at)
                VALUES
                    (:partId, :partCode, :partName, :oldHpp, :newHpp, :selisih,
                     :note, :changedBy, 0, SYSDATETIME())
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("partId", partId)
                .addValue("partCode", partCode)
                .addValue("partName", partName)
                .addValue("oldHpp", oldHpp)
                .addValue("newHpp", newHpp)
                .addValue("selisih", selisih)
                .addValue("note", supplierNote != null ? supplierNote : "")
                .addValue("changedBy", changedBy));
    }

    public List<HppPriceHistoryDto> findHppHistory(boolean unacknowledgedOnly, int limit) {
        String sql = """
                SELECT TOP (:limit)
                       history_id, part_id, part_code, part_name, old_hpp, new_hpp, selisih_hpp,
                       ISNULL(supplier_note, N'') AS supplier_note, changed_by,
                       is_acknowledged_by_owner, changed_at
                FROM dbo.tr_hpp_price_history
                WHERE (:unackOnly = 0 OR is_acknowledged_by_owner = 0)
                ORDER BY is_acknowledged_by_owner ASC, changed_at DESC, history_id DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("limit", limit)
                .addValue("unackOnly", unacknowledgedOnly ? 1 : 0), (rs, rowNum) -> {
            BigDecimal oldHpp = rs.getBigDecimal("old_hpp");
            BigDecimal newHpp = rs.getBigDecimal("new_hpp");
            BigDecimal selisih = rs.getBigDecimal("selisih_hpp");
            double pct = oldHpp.compareTo(BigDecimal.ZERO) > 0
                    ? selisih.multiply(BigDecimal.valueOf(100))
                    .divide(oldHpp, 1, RoundingMode.HALF_UP).doubleValue()
                    : 0.0;
            return new HppPriceHistoryDto(
                    rs.getInt("history_id"),
                    rs.getInt("part_id"),
                    rs.getString("part_code"),
                    rs.getString("part_name"),
                    oldHpp,
                    newHpp,
                    selisih,
                    pct,
                    rs.getString("supplier_note"),
                    rs.getString("changed_by"),
                    rs.getBoolean("is_acknowledged_by_owner"),
                    rs.getTimestamp("changed_at").toLocalDateTime()
            );
        });
    }

    public int acknowledgeHppHistory(int historyId) {
        String sql = """
                UPDATE dbo.tr_hpp_price_history
                SET is_acknowledged_by_owner = 1
                WHERE history_id = :historyId
                """;
        return jdbc.update(sql, new MapSqlParameterSource("historyId", historyId));
    }
}
