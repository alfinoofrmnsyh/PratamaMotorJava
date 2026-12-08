package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.PosModels.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
public class PosRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public PosRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String generateNextInvoiceNumber() {
        String prefix = "INV-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        String sql = """
                SELECT ISNULL(MAX(TRY_CAST(RIGHT(invoice_number, 4) AS INT)), 0)
                FROM dbo.tr_pos_transactions WITH (UPDLOCK, HOLDLOCK)
                WHERE invoice_number LIKE :prefixPattern
                """;
        Integer maxSeq = jdbc.queryForObject(sql, new MapSqlParameterSource("prefixPattern", prefix + "%"), Integer.class);
        int next = (maxSeq != null ? maxSeq : 0) + 1;
        return prefix + String.format("%04d", next);
    }

    public int insertTransactionHeader(
            String invoiceNumber, Integer spkId, String transactionType, int cashierId,
            String customerName, String customerPhone, BigDecimal subtotalAmount,
            BigDecimal discountAmount, BigDecimal grandTotal, String paymentMethod,
            BigDecimal cashReceived, BigDecimal changeAmount, LocalDate dueDate,
            BigDecimal paidAmount, BigDecimal remainingBalance, String paymentStatus,
            BigDecimal mechanicCommissionTotal, String notes
    ) {
        String sql = """
                INSERT INTO dbo.tr_pos_transactions
                    (invoice_number, transaction_date, spk_id, transaction_type, cashier_id,
                     customer_name, customer_phone, subtotal_amount, discount_amount, grand_total,
                     payment_method, cash_received, change_amount, due_date, paid_amount,
                     remaining_balance, payment_status, mechanic_commission_total, notes)
                VALUES
                    (:invNo, SYSDATETIME(), :spkId, :txType, :cashierId,
                     :custName, :custPhone, :subtotal, :discount, :grandTotal,
                     :method, :cashRec, :chgAmt, :dueDate, :paidAmt,
                     :remBal, :payStatus, :commTotal, :notes)
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("invNo", invoiceNumber)
                .addValue("spkId", spkId)
                .addValue("txType", transactionType)
                .addValue("cashierId", cashierId)
                .addValue("custName", customerName)
                .addValue("custPhone", customerPhone != null ? customerPhone : "")
                .addValue("subtotal", subtotalAmount)
                .addValue("discount", discountAmount)
                .addValue("grandTotal", grandTotal)
                .addValue("method", paymentMethod)
                .addValue("cashRec", cashReceived)
                .addValue("chgAmt", changeAmount)
                .addValue("dueDate", dueDate)
                .addValue("paidAmt", paidAmount)
                .addValue("remBal", remainingBalance)
                .addValue("payStatus", paymentStatus)
                .addValue("commTotal", mechanicCommissionTotal)
                .addValue("notes", notes != null ? notes : ""), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void insertTransactionItem(int transactionId, String itemType, Integer serviceId, Integer partId,
                                      String itemName, int qty, BigDecimal unitCostPrice,
                                      BigDecimal unitSellingPrice, BigDecimal subtotal,
                                      BigDecimal commissionAmount, BigDecimal grossProfit) {
        String sql = """
                INSERT INTO dbo.tr_pos_transaction_items
                    (transaction_id, item_type, service_id, part_id, item_name, qty,
                     unit_cost_price, unit_selling_price, subtotal, commission_amount, gross_profit)
                VALUES
                    (:txId, :itemType, :serviceId, :partId, :itemName, :qty,
                     :unitCost, :unitSell, :subtotal, :commAmt, :grossProfit)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("txId", transactionId)
                .addValue("itemType", itemType)
                .addValue("serviceId", serviceId)
                .addValue("partId", partId)
                .addValue("itemName", itemName)
                .addValue("qty", qty)
                .addValue("unitCost", unitCostPrice)
                .addValue("unitSell", unitSellingPrice)
                .addValue("subtotal", subtotal)
                .addValue("commAmt", commissionAmount)
                .addValue("grossProfit", grossProfit));
    }

    public List<PosTransactionDto> findTransactions(LocalDate fromDate, LocalDate toDate,
                                                    String search, boolean onlyReceivables, int limit) {
        String cleanSearch = search == null ? "" : search.trim();
        String sql = """
                SELECT TOP (:limit)
                       t.transaction_id, t.invoice_number, t.transaction_date, t.spk_id,
                       ISNULL(o.spk_number, N'') AS spk_number, ISNULL(o.plate_number, N'') AS plate_number,
                       ISNULL(m.full_name, N'') AS mechanic_name,
                       t.transaction_type, t.cashier_id, u.full_name AS cashier_name,
                       ISNULL(t.customer_name, N'Pelanggan Umum') AS customer_name,
                       ISNULL(t.customer_phone, N'') AS customer_phone,
                       t.subtotal_amount, t.discount_amount, t.grand_total, t.payment_method,
                       t.cash_received, t.change_amount, t.due_date, t.paid_amount,
                       t.remaining_balance, t.payment_status, t.mechanic_commission_total,
                       ISNULL(t.notes, N'') AS notes
                FROM dbo.tr_pos_transactions t
                INNER JOIN dbo.ms_users u ON u.user_id = t.cashier_id
                LEFT JOIN dbo.tr_service_orders o ON o.spk_id = t.spk_id
                LEFT JOIN dbo.ms_mechanics m ON m.mechanic_id = o.mechanic_id
                WHERE (:fromDate IS NULL OR CAST(t.transaction_date AS DATE) >= :fromDate)
                  AND (:toDate IS NULL OR CAST(t.transaction_date AS DATE) <= :toDate)
                  AND (:onlyReceivables = 0 OR (t.payment_method = N'TEMPO' AND t.payment_status = N'BELUM_LUNAS'))
                  AND (:search = N'' OR t.invoice_number LIKE :pattern OR t.customer_name LIKE :pattern
                       OR ISNULL(o.plate_number, N'') LIKE :pattern OR ISNULL(o.spk_number, N'') LIKE :pattern)
                ORDER BY t.transaction_date DESC, t.transaction_id DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("limit", limit)
                .addValue("fromDate", fromDate)
                .addValue("toDate", toDate)
                .addValue("onlyReceivables", onlyReceivables ? 1 : 0)
                .addValue("search", cleanSearch)
                .addValue("pattern", "%" + cleanSearch + "%"), (rs, rowNum) -> mapTxHeader(rs, List.of()));
    }

    public Optional<PosTransactionDto> findTransactionWithItems(int transactionId, boolean lockForUpdate) {
        String hint = lockForUpdate ? " WITH (UPDLOCK, ROWLOCK) " : " ";
        String sql = """
                SELECT t.transaction_id, t.invoice_number, t.transaction_date, t.spk_id,
                       ISNULL(o.spk_number, N'') AS spk_number, ISNULL(o.plate_number, N'') AS plate_number,
                       ISNULL(m.full_name, N'') AS mechanic_name,
                       t.transaction_type, t.cashier_id, u.full_name AS cashier_name,
                       ISNULL(t.customer_name, N'Pelanggan Umum') AS customer_name,
                       ISNULL(t.customer_phone, N'') AS customer_phone,
                       t.subtotal_amount, t.discount_amount, t.grand_total, t.payment_method,
                       t.cash_received, t.change_amount, t.due_date, t.paid_amount,
                       t.remaining_balance, t.payment_status, t.mechanic_commission_total,
                       ISNULL(t.notes, N'') AS notes
                FROM dbo.tr_pos_transactions t""" + hint + """
                INNER JOIN dbo.ms_users u ON u.user_id = t.cashier_id
                LEFT JOIN dbo.tr_service_orders o ON o.spk_id = t.spk_id
                LEFT JOIN dbo.ms_mechanics m ON m.mechanic_id = o.mechanic_id
                WHERE t.transaction_id = :txId
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("txId", transactionId),
                (rs, rowNum) -> mapTxHeader(rs, List.of()));
        if (list.isEmpty()) {
            return Optional.empty();
        }
        PosTransactionDto h = list.getFirst();
        List<PosTransactionItemDto> items = findTransactionItems(transactionId);
        return Optional.of(new PosTransactionDto(
                h.transactionId(), h.invoiceNumber(), h.transactionDate(), h.spkId(), h.spkNumber(),
                h.plateNumber(), h.mechanicName(), h.transactionType(), h.cashierId(), h.cashierName(), h.customerName(),
                h.customerPhone(), h.subtotalAmount(), h.discountAmount(), h.grandTotal(),
                h.paymentMethod(), h.cashReceived(), h.changeAmount(), h.dueDate(), h.paidAmount(),
                h.remainingBalance(), h.paymentStatus(), h.mechanicCommissionTotal(), h.notes(), items
        ));
    }

    public List<PosTransactionItemDto> findTransactionItems(int transactionId) {
        String sql = """
                SELECT tx_item_id, transaction_id, item_type, service_id, part_id, item_name,
                       qty, unit_cost_price, unit_selling_price, subtotal, commission_amount, gross_profit
                FROM dbo.tr_pos_transaction_items
                WHERE transaction_id = :txId
                ORDER BY tx_item_id ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("txId", transactionId), (rs, rowNum) -> new PosTransactionItemDto(
                rs.getInt("tx_item_id"),
                rs.getInt("transaction_id"),
                rs.getString("item_type"),
                (Integer) rs.getObject("service_id"),
                (Integer) rs.getObject("part_id"),
                rs.getString("item_name"),
                rs.getInt("qty"),
                rs.getBigDecimal("unit_cost_price"),
                rs.getBigDecimal("unit_selling_price"),
                rs.getBigDecimal("subtotal"),
                rs.getBigDecimal("commission_amount"),
                rs.getBigDecimal("gross_profit")
        ));
    }

    public void insertReceivablePayment(int transactionId, BigDecimal amountPaid, String paymentMethod,
                                        int receivedBy, String notes) {
        String sql = """
                INSERT INTO dbo.tr_receivable_payments
                    (transaction_id, payment_date, amount_paid, payment_method, received_by, notes)
                VALUES
                    (:txId, SYSDATETIME(), :amt, :method, :uid, :notes)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("txId", transactionId)
                .addValue("amt", amountPaid)
                .addValue("method", paymentMethod)
                .addValue("uid", receivedBy)
                .addValue("notes", notes != null ? notes : ""));
    }

    public void updateTransactionReceivableBalance(int transactionId, BigDecimal paidAmount,
                                                   BigDecimal remainingBalance, String paymentStatus) {
        String sql = """
                UPDATE dbo.tr_pos_transactions
                SET paid_amount = :paidAmt, remaining_balance = :remBal, payment_status = :status
                WHERE transaction_id = :txId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("txId", transactionId)
                .addValue("paidAmt", paidAmount)
                .addValue("remBal", remainingBalance)
                .addValue("status", paymentStatus));
    }

    public List<ReceivablePaymentDto> findReceivablePayments(int transactionId) {
        String sql = """
                SELECT p.payment_id, p.transaction_id, p.payment_date, p.amount_paid, p.payment_method,
                       p.received_by, u.full_name AS received_by_name, ISNULL(p.notes, N'') AS notes
                FROM dbo.tr_receivable_payments p
                INNER JOIN dbo.ms_users u ON u.user_id = p.received_by
                WHERE p.transaction_id = :txId
                ORDER BY p.payment_date DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("txId", transactionId), (rs, rowNum) -> new ReceivablePaymentDto(
                rs.getInt("payment_id"),
                rs.getInt("transaction_id"),
                rs.getTimestamp("payment_date").toLocalDateTime(),
                rs.getBigDecimal("amount_paid"),
                rs.getString("payment_method"),
                rs.getInt("received_by"),
                rs.getString("received_by_name"),
                rs.getString("notes")
        ));
    }

    public ShiftPreviewDto computeShiftPreview(int cashierId, LocalDateTime shiftStart, BigDecimal openingCash) {
        String sqlSales = """
                SELECT COUNT(1) AS tx_count,
                       ISNULL(SUM(CASE WHEN payment_method = N'CASH'  THEN grand_total ELSE 0 END), 0) AS cash_sales,
                       ISNULL(SUM(CASE WHEN payment_method = N'QRIS'  THEN grand_total ELSE 0 END), 0) AS qris_total,
                       ISNULL(SUM(CASE WHEN payment_method = N'DEBIT' THEN grand_total ELSE 0 END), 0) AS debit_total,
                       ISNULL(SUM(CASE WHEN payment_method = N'TEMPO' THEN remaining_balance ELSE 0 END), 0) AS tempo_total
                FROM dbo.tr_pos_transactions
                WHERE transaction_date >= :startDt
                  AND (:uid = 0 OR cashier_id = :uid)
                """;
        var salesParams = new MapSqlParameterSource()
                .addValue("startDt", Timestamp.valueOf(shiftStart))
                .addValue("uid", cashierId);

        var row = jdbc.queryForMap(sqlSales, salesParams);
        int txCount = ((Number) row.get("tx_count")).intValue();
        BigDecimal cashSales = (BigDecimal) row.get("cash_sales");
        BigDecimal qrisTotal = (BigDecimal) row.get("qris_total");
        BigDecimal debitTotal = (BigDecimal) row.get("debit_total");
        BigDecimal tempoTotal = (BigDecimal) row.get("tempo_total");

        String sqlTempoCash = """
                SELECT ISNULL(SUM(CASE WHEN payment_method = N'CASH' THEN amount_paid ELSE 0 END), 0)
                FROM dbo.tr_receivable_payments
                WHERE payment_date >= :startDt
                  AND (:uid = 0 OR received_by = :uid)
                """;
        BigDecimal tempoCash = jdbc.queryForObject(sqlTempoCash, salesParams, BigDecimal.class);
        if (tempoCash == null) tempoCash = BigDecimal.ZERO;

        BigDecimal expectedCash = openingCash.add(cashSales).add(tempoCash);
        return new ShiftPreviewDto(shiftStart, openingCash, txCount, cashSales, tempoCash,
                expectedCash, qrisTotal, debitTotal, tempoTotal);
    }

    public int insertCashierShift(String shiftCode, int cashierId, LocalDateTime shiftStart,
                                  BigDecimal openingCash, BigDecimal expectedCash, BigDecimal actualCash,
                                  BigDecimal varianceAmount, BigDecimal qrisTotal, BigDecimal debitTotal,
                                  BigDecimal tempoTotal, int txCount, String notes) {
        String sql = """
                INSERT INTO dbo.tr_cashier_shifts
                    (shift_code, cashier_id, shift_start, shift_end, opening_cash, expected_cash,
                     actual_cash, variance_amount, qris_total, debit_total, tempo_total, transaction_count, notes)
                VALUES
                    (:code, :uid, :sstart, SYSDATETIME(), :openCash, :expCash,
                     :actCash, :varAmt, :qris, :debit, :tempo, :cnt, :notes)
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("code", shiftCode)
                .addValue("uid", cashierId)
                .addValue("sstart", Timestamp.valueOf(shiftStart))
                .addValue("openCash", openingCash)
                .addValue("expCash", expectedCash)
                .addValue("actCash", actualCash)
                .addValue("varAmt", varianceAmount)
                .addValue("qris", qrisTotal)
                .addValue("debit", debitTotal)
                .addValue("tempo", tempoTotal)
                .addValue("cnt", txCount)
                .addValue("notes", notes != null ? notes : ""), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public List<CashierShiftDto> findRecentShifts(int limit) {
        String sql = """
                SELECT TOP (:limit) s.shift_id, s.shift_code, s.cashier_id, u.full_name AS cashier_name,
                       s.shift_start, s.shift_end, s.opening_cash, s.expected_cash, s.actual_cash,
                       s.variance_amount, s.qris_total, s.debit_total, s.tempo_total,
                       s.transaction_count, ISNULL(s.notes, N'') AS notes
                FROM dbo.tr_cashier_shifts s
                INNER JOIN dbo.ms_users u ON u.user_id = s.cashier_id
                ORDER BY s.shift_end DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new CashierShiftDto(
                rs.getInt("shift_id"),
                rs.getString("shift_code"),
                rs.getInt("cashier_id"),
                rs.getString("cashier_name"),
                rs.getTimestamp("shift_start").toLocalDateTime(),
                rs.getTimestamp("shift_end").toLocalDateTime(),
                rs.getBigDecimal("opening_cash"),
                rs.getBigDecimal("expected_cash"),
                rs.getBigDecimal("actual_cash"),
                rs.getBigDecimal("variance_amount"),
                rs.getBigDecimal("qris_total"),
                rs.getBigDecimal("debit_total"),
                rs.getBigDecimal("tempo_total"),
                rs.getInt("transaction_count"),
                rs.getString("notes")
        ));
    }

    private PosTransactionDto mapTxHeader(ResultSet rs, List<PosTransactionItemDto> items) throws SQLException {
        Date dueSql = rs.getDate("due_date");
        return new PosTransactionDto(
                rs.getInt("transaction_id"),
                rs.getString("invoice_number"),
                rs.getTimestamp("transaction_date").toLocalDateTime(),
                (Integer) rs.getObject("spk_id"),
                rs.getString("spk_number"),
                rs.getString("plate_number"),
                rs.getString("mechanic_name"),
                rs.getString("transaction_type"),
                rs.getInt("cashier_id"),
                rs.getString("cashier_name"),
                rs.getString("customer_name"),
                rs.getString("customer_phone"),
                rs.getBigDecimal("subtotal_amount"),
                rs.getBigDecimal("discount_amount"),
                rs.getBigDecimal("grand_total"),
                rs.getString("payment_method"),
                rs.getBigDecimal("cash_received"),
                rs.getBigDecimal("change_amount"),
                dueSql != null ? dueSql.toLocalDate() : null,
                rs.getBigDecimal("paid_amount"),
                rs.getBigDecimal("remaining_balance"),
                rs.getString("payment_status"),
                rs.getBigDecimal("mechanic_commission_total"),
                rs.getString("notes"),
                items
        );
    }
}
