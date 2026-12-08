package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.DashboardModels.*;
import com.pratamamotor.api.model.FinanceModels.*;
import com.pratamamotor.api.model.InventoryModels;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public class DashboardAndReportRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final InboundAndHppRepository inboundAndHppRepository;

    public DashboardAndReportRepository(
            NamedParameterJdbcTemplate jdbc,
            InboundAndHppRepository inboundAndHppRepository
    ) {
        this.jdbc = jdbc;
        this.inboundAndHppRepository = inboundAndHppRepository;
    }

    public DashboardSummaryResponse getDashboardSummary(LocalDate today) {
        String kpiSql = """
                SELECT
                    ISNULL((SELECT SUM(grand_total) FROM dbo.tr_pos_transactions WHERE CAST(transaction_date AS DATE) = :today), 0) AS omzet_hari_ini,
                    (SELECT COUNT(1) FROM dbo.tr_pos_transactions WHERE CAST(transaction_date AS DATE) = :today) AS nota_hari_ini,
                    ISNULL((
                        SELECT SUM(ti.subtotal)
                        FROM dbo.tr_pos_transaction_items ti
                        INNER JOIN dbo.tr_pos_transactions t ON t.transaction_id = ti.transaction_id
                        WHERE CAST(t.transaction_date AS DATE) = :today AND ti.item_type = N'SERVICE'
                    ), 0) AS jasa_hari_ini,
                    ISNULL((
                        SELECT SUM(ti.subtotal)
                        FROM dbo.tr_pos_transaction_items ti
                        INNER JOIN dbo.tr_pos_transactions t ON t.transaction_id = ti.transaction_id
                        WHERE CAST(t.transaction_date AS DATE) = :today AND ti.item_type = N'PART'
                    ), 0) AS part_hari_ini,
                    ISNULL((
                        SELECT SUM(ti.gross_profit) - ISNULL(SUM(DISTINCT_DISC.disc), 0)
                        FROM dbo.tr_pos_transaction_items ti
                        INNER JOIN dbo.tr_pos_transactions t ON t.transaction_id = ti.transaction_id
                        OUTER APPLY (SELECT t.discount_amount / NULLIF((SELECT COUNT(1) FROM dbo.tr_pos_transaction_items x WHERE x.transaction_id = t.transaction_id), 0) AS disc) DISTINCT_DISC
                        WHERE CAST(t.transaction_date AS DATE) = :today
                    ), 0) AS laba_kotor_hari_ini,
                    (SELECT COUNT(1) FROM dbo.tr_mechanic_attendance a INNER JOIN dbo.ms_mechanics m ON m.mechanic_id = a.mechanic_id WHERE a.attendance_date = :today AND a.status = N'HADIR' AND m.is_active = 1) AS mekanik_hadir,
                    (SELECT COUNT(1) FROM dbo.ms_mechanics WHERE is_active = 1) AS total_mekanik,
                    (SELECT COUNT(1) FROM dbo.ms_spareparts WHERE is_active = 1 AND stock_qty <= min_stock_qty) AS stok_menipis,
                    (SELECT COUNT(1) FROM dbo.tr_service_orders WHERE status = N'MENUNGGU') AS spk_menunggu,
                    (SELECT COUNT(1) FROM dbo.tr_service_orders WHERE status = N'DIKERJAKAN') AS spk_dikerjakan,
                    (SELECT COUNT(1) FROM dbo.tr_service_orders WHERE status = N'SELESAI') AS spk_selesai,
                    (SELECT COUNT(1) FROM dbo.tr_service_orders WHERE status = N'LUNAS' AND CAST(paid_at AS DATE) = :today) AS spk_lunas_hari_ini,
                    ISNULL((SELECT SUM(remaining_balance) FROM dbo.tr_pos_transactions WHERE payment_method = N'TEMPO' AND payment_status = N'BELUM_LUNAS'), 0) AS piutang_aktif
                """;
        var todayParams = new MapSqlParameterSource("today", today);
        var kpi = jdbc.queryForMap(kpiSql, todayParams);

        String weeklySql = """
                SELECT FORMAT(CAST(t.transaction_date AS DATE), 'dd/MM') AS date_label,
                       CAST(t.transaction_date AS DATE) AS dt,
                       ISNULL(SUM(t.grand_total), 0) AS omzet,
                       ISNULL(SUM(t.grand_total), 0)
                         - ISNULL(SUM(cost_agg.total_hpp), 0)
                         - ISNULL(SUM(t.mechanic_commission_total), 0) AS laba_kotor
                FROM dbo.tr_pos_transactions t
                OUTER APPLY (
                    SELECT SUM(ti.unit_cost_price * ti.qty) AS total_hpp
                    FROM dbo.tr_pos_transaction_items ti
                    WHERE ti.transaction_id = t.transaction_id
                ) cost_agg
                WHERE CAST(t.transaction_date AS DATE) >= DATEADD(DAY, -6, :today)
                GROUP BY CAST(t.transaction_date AS DATE)
                ORDER BY dt ASC
                """;
        List<DailyRevenuePoint> weeklyChart = jdbc.query(weeklySql, todayParams, (rs, rowNum) -> new DailyRevenuePoint(
                rs.getString("date_label"),
                rs.getBigDecimal("omzet"),
                rs.getBigDecimal("laba_kotor")
        ));

        String catSql = """
                SELECT CASE
                           WHEN ti.item_type = N'SERVICE' THEN N'Jasa Servis'
                           ELSE ISNULL(c.category_name, N'Sparepart')
                       END AS category_name,
                       ISNULL(SUM(ti.subtotal), 0) AS total_sales,
                       ISNULL(SUM(ti.qty), 0) AS item_count
                FROM dbo.tr_pos_transaction_items ti
                INNER JOIN dbo.tr_pos_transactions t ON t.transaction_id = ti.transaction_id
                LEFT JOIN dbo.ms_spareparts p ON p.part_id = ti.part_id
                LEFT JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE CAST(t.transaction_date AS DATE) >= DATEADD(DAY, -30, :today)
                GROUP BY CASE WHEN ti.item_type = N'SERVICE' THEN N'Jasa Servis' ELSE ISNULL(c.category_name, N'Sparepart') END
                ORDER BY total_sales DESC
                """;
        List<CategorySharePoint> catShare = jdbc.query(catSql, todayParams, (rs, rowNum) -> new CategorySharePoint(
                rs.getString("category_name"),
                rs.getBigDecimal("total_sales"),
                rs.getInt("item_count")
        ));

        String queueSql = """
                SELECT TOP 20
                       o.spk_id, o.spk_number, o.order_date, o.plate_number, o.customer_name,
                       o.motor_model, m.full_name AS mechanic_name,
                       ISNULL(o.complaint_notes, N'-') AS complaint_notes, o.status, o.grand_total
                FROM dbo.tr_service_orders o
                INNER JOIN dbo.ms_mechanics m ON m.mechanic_id = o.mechanic_id
                WHERE o.status IN (N'MENUNGGU', N'DIKERJAKAN', N'SELESAI')
                   OR (o.status = N'LUNAS' AND CAST(o.paid_at AS DATE) = :today)
                ORDER BY CASE o.status
                             WHEN N'DIKERJAKAN' THEN 1
                             WHEN N'MENUNGGU' THEN 2
                             WHEN N'SELESAI' THEN 3
                             ELSE 4
                         END, o.order_date DESC
                """;
        List<SpkQueueRow> queue = jdbc.query(queueSql, todayParams, (rs, rowNum) -> new SpkQueueRow(
                rs.getInt("spk_id"),
                rs.getString("spk_number"),
                rs.getTimestamp("order_date").toLocalDateTime(),
                rs.getString("plate_number"),
                rs.getString("customer_name"),
                rs.getString("motor_model"),
                rs.getString("mechanic_name"),
                rs.getString("complaint_notes"),
                rs.getString("status"),
                rs.getBigDecimal("grand_total")
        ));

        String lowStockSql = """
                SELECT TOP 20 part_id, sku, part_name, brand, stock_qty, min_stock_qty, rack_location
                FROM dbo.ms_spareparts
                WHERE is_active = 1 AND stock_qty <= min_stock_qty
                ORDER BY (stock_qty - min_stock_qty) ASC, part_name ASC
                """;
        List<LowStockAlertRow> lowStock = jdbc.query(lowStockSql, (rs, rowNum) -> new LowStockAlertRow(
                rs.getInt("part_id"),
                rs.getString("sku"),
                rs.getString("part_name"),
                rs.getString("brand"),
                rs.getInt("stock_qty"),
                rs.getInt("min_stock_qty"),
                rs.getString("rack_location")
        ));

        List<InventoryModels.HppPriceHistoryDto> hppAlerts = inboundAndHppRepository.findHppHistory(true, 15);

        return new DashboardSummaryResponse(
                (BigDecimal) kpi.get("omzet_hari_ini"),
                (BigDecimal) kpi.get("laba_kotor_hari_ini"),
                ((Number) kpi.get("nota_hari_ini")).longValue(),
                (BigDecimal) kpi.get("jasa_hari_ini"),
                (BigDecimal) kpi.get("part_hari_ini"),
                ((Number) kpi.get("mekanik_hadir")).intValue(),
                ((Number) kpi.get("total_mekanik")).intValue(),
                ((Number) kpi.get("stok_menipis")).intValue(),
                ((Number) kpi.get("spk_menunggu")).longValue(),
                ((Number) kpi.get("spk_dikerjakan")).longValue(),
                ((Number) kpi.get("spk_selesai")).longValue(),
                ((Number) kpi.get("spk_lunas_hari_ini")).longValue(),
                (BigDecimal) kpi.get("piutang_aktif"),
                weeklyChart,
                catShare,
                queue,
                lowStock,
                hppAlerts
        );
    }

    public FinancialSummaryResponse getFinancialReport(LocalDate fromDate, LocalDate toDate) {
        var params = new MapSqlParameterSource()
                .addValue("fromDate", fromDate)
                .addValue("toDate", toDate);

        String aggSql = """
                SELECT
                    COUNT(1) AS total_transaksi,
                    ISNULL(SUM(t.grand_total), 0) AS total_omzet,
                    ISNULL(SUM(cost_agg.total_hpp), 0) AS total_hpp,
                    ISNULL(SUM(t.mechanic_commission_total), 0) AS total_komisi
                FROM dbo.tr_pos_transactions t
                OUTER APPLY (
                    SELECT SUM(ti.unit_cost_price * ti.qty) AS total_hpp
                    FROM dbo.tr_pos_transaction_items ti
                    WHERE ti.transaction_id = t.transaction_id
                ) cost_agg
                WHERE CAST(t.transaction_date AS DATE) BETWEEN :fromDate AND :toDate
                """;
        var agg = jdbc.queryForMap(aggSql, params);
        BigDecimal totalOmzet = (BigDecimal) agg.get("total_omzet");
        BigDecimal totalHpp = (BigDecimal) agg.get("total_hpp");
        BigDecimal totalKomisi = (BigDecimal) agg.get("total_komisi");
        BigDecimal labaKotorBersih = totalOmzet.subtract(totalHpp).subtract(totalKomisi);
        long totalTx = ((Number) agg.get("total_transaksi")).longValue();

        BigDecimal piutangAktif = jdbc.queryForObject(
                "SELECT ISNULL(SUM(remaining_balance), 0) FROM dbo.tr_pos_transactions WHERE payment_method = N'TEMPO' AND payment_status = N'BELUM_LUNAS'",
                new MapSqlParameterSource(), BigDecimal.class);
        if (piutangAktif == null) piutangAktif = BigDecimal.ZERO;

        Long totalSpkLunas = jdbc.queryForObject("""
                SELECT COUNT(1)
                FROM dbo.tr_service_orders
                WHERE status = N'LUNAS' AND CAST(paid_at AS DATE) BETWEEN :fromDate AND :toDate
                """, params, Long.class);

        String mechCommSql = """
                SELECT m.mechanic_id, m.mechanic_code, m.full_name AS mechanic_name,
                       COUNT(o.spk_id) AS total_spk_count,
                       ISNULL(SUM(o.labor_subtotal), 0) AS total_labor_revenue,
                       ISNULL(SUM(o.mechanic_commission_total), 0) AS total_commission_amount
                FROM dbo.ms_mechanics m
                LEFT JOIN dbo.tr_service_orders o
                       ON o.mechanic_id = m.mechanic_id
                      AND o.status IN (N'SELESAI', N'LUNAS')
                      AND CAST(ISNULL(o.paid_at, o.completed_at) AS DATE) BETWEEN :fromDate AND :toDate
                WHERE m.is_active = 1
                GROUP BY m.mechanic_id, m.mechanic_code, m.full_name
                ORDER BY total_commission_amount DESC, m.mechanic_code ASC
                """;
        List<MechanicCommissionRow> mechRows = jdbc.query(mechCommSql, params, (rs, rowNum) -> new MechanicCommissionRow(
                rs.getInt("mechanic_id"),
                rs.getString("mechanic_code"),
                rs.getString("mechanic_name"),
                rs.getInt("total_spk_count"),
                rs.getBigDecimal("total_labor_revenue"),
                rs.getBigDecimal("total_commission_amount")
        ));

        String dailySql = """
                SELECT CAST(t.transaction_date AS DATE) AS dt,
                       COUNT(1) AS tx_count,
                       ISNULL(SUM(t.grand_total), 0) AS omzet,
                       ISNULL(SUM(cost_agg.total_hpp), 0) AS hpp,
                       ISNULL(SUM(t.mechanic_commission_total), 0) AS komisi
                FROM dbo.tr_pos_transactions t
                OUTER APPLY (
                    SELECT SUM(ti.unit_cost_price * ti.qty) AS total_hpp
                    FROM dbo.tr_pos_transaction_items ti
                    WHERE ti.transaction_id = t.transaction_id
                ) cost_agg
                WHERE CAST(t.transaction_date AS DATE) BETWEEN :fromDate AND :toDate
                GROUP BY CAST(t.transaction_date AS DATE)
                ORDER BY dt DESC
                """;
        List<DailyFinancialRow> dailyRows = jdbc.query(dailySql, params, (rs, rowNum) -> {
            BigDecimal omzet = rs.getBigDecimal("omzet");
            BigDecimal hpp = rs.getBigDecimal("hpp");
            BigDecimal komisi = rs.getBigDecimal("komisi");
            return new DailyFinancialRow(
                    rs.getDate("dt").toLocalDate(),
                    rs.getInt("tx_count"),
                    omzet,
                    hpp,
                    komisi,
                    omzet.subtract(hpp).subtract(komisi)
            );
        });

        return new FinancialSummaryResponse(
                fromDate,
                toDate,
                totalOmzet,
                totalHpp,
                totalKomisi,
                labaKotorBersih,
                piutangAktif,
                totalTx,
                totalSpkLunas != null ? totalSpkLunas : 0L,
                mechRows,
                dailyRows
        );
    }
}
