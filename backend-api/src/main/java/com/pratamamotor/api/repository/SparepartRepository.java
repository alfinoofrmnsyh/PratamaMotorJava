package com.pratamamotor.api.repository;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.model.InventoryModels.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class SparepartRepository {

    private final NamedParameterJdbcTemplate jdbc;

    private static final RowMapper<SparepartDto> SPAREPART_MAPPER = (rs, rowNum) -> new SparepartDto(
            rs.getInt("part_id"),
            rs.getInt("category_id"),
            rs.getString("category_name"),
            rs.getString("sku"),
            rs.getString("barcode"),
            rs.getString("part_name"),
            rs.getString("brand"),
            rs.getString("compatible_motors"),
            rs.getBigDecimal("purchase_price"),
            rs.getBigDecimal("selling_price"),
            rs.getInt("stock_qty"),
            rs.getInt("min_stock_qty"),
            rs.getString("rack_location"),
            rs.getBoolean("is_active")
    );

    public SparepartRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<CategoryDto> findAllCategories() {
        String sql = "SELECT category_id, category_name, ISNULL(description, N'') AS description FROM dbo.ms_categories ORDER BY category_name ASC";
        return jdbc.query(sql, (rs, rowNum) -> new CategoryDto(
                rs.getInt("category_id"),
                rs.getString("category_name"),
                rs.getString("description")
        ));
    }

    public List<SparepartDto> findSpareparts(String search, Integer categoryId, boolean lowStockOnly, boolean activeOnly) {
        String sql = """
                SELECT p.part_id, p.category_id, c.category_name, p.sku, p.barcode, p.part_name,
                       p.brand, p.compatible_motors, p.purchase_price, p.selling_price,
                       p.stock_qty, p.min_stock_qty, p.rack_location, p.is_active
                FROM dbo.ms_spareparts p
                INNER JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE (:activeOnly = 0 OR p.is_active = 1)
                  AND (:categoryId IS NULL OR p.category_id = :categoryId)
                  AND (:lowStockOnly = 0 OR p.stock_qty <= p.min_stock_qty)
                  AND (:search = N'' OR p.sku LIKE :pattern OR p.barcode LIKE :pattern
                       OR p.part_name LIKE :pattern OR p.brand LIKE :pattern OR p.compatible_motors LIKE :pattern)
                ORDER BY p.part_name ASC
                """;
        String cleanSearch = search == null ? "" : search.trim();
        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("activeOnly", activeOnly ? 1 : 0)
                .addValue("categoryId", categoryId)
                .addValue("lowStockOnly", lowStockOnly ? 1 : 0)
                .addValue("search", cleanSearch)
                .addValue("pattern", "%" + cleanSearch + "%"), SPAREPART_MAPPER);
    }

    public Optional<SparepartDto> findById(int partId) {
        String sql = """
                SELECT p.part_id, p.category_id, c.category_name, p.sku, p.barcode, p.part_name,
                       p.brand, p.compatible_motors, p.purchase_price, p.selling_price,
                       p.stock_qty, p.min_stock_qty, p.rack_location, p.is_active
                FROM dbo.ms_spareparts p
                INNER JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE p.part_id = :partId
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("partId", partId), SPAREPART_MAPPER);
        return list.stream().findFirst();
    }

    public Optional<SparepartDto> findByBarcodeOrSku(String code) {
        String sql = """
                SELECT TOP 1 p.part_id, p.category_id, c.category_name, p.sku, p.barcode, p.part_name,
                       p.brand, p.compatible_motors, p.purchase_price, p.selling_price,
                       p.stock_qty, p.min_stock_qty, p.rack_location, p.is_active
                FROM dbo.ms_spareparts p
                INNER JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE p.is_active = 1 AND (LOWER(p.barcode) = LOWER(:code) OR LOWER(p.sku) = LOWER(:code))
                """;
        var list = jdbc.query(sql, new MapSqlParameterSource("code", code.trim()), SPAREPART_MAPPER);
        return list.stream().findFirst();
    }

    /**
     * Memotong stok sparepart secara atomik menggunakan row lock UPDLOCK, ROWLOCK di dalam transaksi.
     */
    public SparepartDto deductStockAtomic(int partId, int qty, String movementType,
                                          String refNo, String notes, int userId) {
        String lockSql = """
                SELECT p.part_id, p.category_id, c.category_name, p.sku, p.barcode, p.part_name,
                       p.brand, p.compatible_motors, p.purchase_price, p.selling_price,
                       p.stock_qty, p.min_stock_qty, p.rack_location, p.is_active
                FROM dbo.ms_spareparts p WITH (UPDLOCK, ROWLOCK)
                INNER JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE p.part_id = :partId
                """;
        var list = jdbc.query(lockSql, new MapSqlParameterSource("partId", partId), SPAREPART_MAPPER);
        SparepartDto part = list.stream().findFirst()
                .orElseThrow(() -> new BusinessException("Sparepart ID " + partId + " tidak ditemukan."));

        if (!part.active()) {
            throw new BusinessException("Sparepart '" + part.partName() + "' berstatus nonaktif.");
        }
        if (part.stockQty() < qty) {
            throw new BusinessException("Stok '" + part.partName() + "' tidak cukup (tersisa "
                    + part.stockQty() + ", diminta " + qty + ").");
        }

        int newQty = part.stockQty() - qty;
        jdbc.update("UPDATE dbo.ms_spareparts SET stock_qty = :newQty WHERE part_id = :partId",
                new MapSqlParameterSource()
                        .addValue("newQty", newQty)
                        .addValue("partId", partId));

        insertStockMovement(partId, movementType, -qty, part.stockQty(), newQty,
                part.purchasePrice(), refNo, notes, userId);

        return new SparepartDto(
                part.partId(), part.categoryId(), part.categoryName(), part.sku(), part.barcode(),
                part.partName(), part.brand(), part.compatibleMotors(), part.purchasePrice(),
                part.sellingPrice(), newQty, part.minStockQty(), part.rackLocation(), part.active()
        );
    }

    /**
     * Menambah stok sparepart (barang masuk / retur SPK) secara atomik dengan UPDLOCK, ROWLOCK.
     */
    public SparepartDto addStockAtomic(int partId, int qty, BigDecimal newCostPriceOrNull,
                                       String movementType, String refNo, String notes, int userId) {
        String lockSql = """
                SELECT p.part_id, p.category_id, c.category_name, p.sku, p.barcode, p.part_name,
                       p.brand, p.compatible_motors, p.purchase_price, p.selling_price,
                       p.stock_qty, p.min_stock_qty, p.rack_location, p.is_active
                FROM dbo.ms_spareparts p WITH (UPDLOCK, ROWLOCK)
                INNER JOIN dbo.ms_categories c ON c.category_id = p.category_id
                WHERE p.part_id = :partId
                """;
        var list = jdbc.query(lockSql, new MapSqlParameterSource("partId", partId), SPAREPART_MAPPER);
        SparepartDto part = list.stream().findFirst()
                .orElseThrow(() -> new BusinessException("Sparepart ID " + partId + " tidak ditemukan."));

        int newQty = part.stockQty() + qty;
        BigDecimal effectiveCost = newCostPriceOrNull != null ? newCostPriceOrNull : part.purchasePrice();

        jdbc.update("""
                        UPDATE dbo.ms_spareparts
                        SET stock_qty = :newQty, purchase_price = :costPrice
                        WHERE part_id = :partId
                        """,
                new MapSqlParameterSource()
                        .addValue("newQty", newQty)
                        .addValue("costPrice", effectiveCost)
                        .addValue("partId", partId));

        insertStockMovement(partId, movementType, qty, part.stockQty(), newQty,
                effectiveCost, refNo, notes, userId);

        return new SparepartDto(
                part.partId(), part.categoryId(), part.categoryName(), part.sku(), part.barcode(),
                part.partName(), part.brand(), part.compatibleMotors(), effectiveCost,
                part.sellingPrice(), newQty, part.minStockQty(), part.rackLocation(), part.active()
        );
    }

    public void insertStockMovement(int partId, String movementType, int qtyChange, int qtyBefore, int qtyAfter,
                                    BigDecimal unitCostPrice, String refNo, String notes, int createdBy) {
        String sql = """
                INSERT INTO dbo.tr_stock_movements
                    (part_id, movement_type, qty_change, qty_before, qty_after, unit_cost_price, ref_no, notes, created_by, created_at)
                VALUES
                    (:partId, :movementType, :qtyChange, :qtyBefore, :qtyAfter, :unitCostPrice, :refNo, :notes, :createdBy, SYSDATETIME())
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("partId", partId)
                .addValue("movementType", movementType)
                .addValue("qtyChange", qtyChange)
                .addValue("qtyBefore", qtyBefore)
                .addValue("qtyAfter", qtyAfter)
                .addValue("unitCostPrice", unitCostPrice)
                .addValue("refNo", refNo)
                .addValue("notes", notes != null ? notes : "")
                .addValue("createdBy", createdBy));
    }

    public int createSparepart(SaveSparepartRequest req) {
        String sql = """
                INSERT INTO dbo.ms_spareparts
                    (category_id, sku, barcode, part_name, brand, compatible_motors,
                     purchase_price, selling_price, stock_qty, min_stock_qty, rack_location, is_active, created_at)
                VALUES
                    (:categoryId, :sku, :barcode, :partName, :brand, :compatibleMotors,
                     :purchasePrice, :sellingPrice, :stockQty, :minStockQty, :rackLocation, :active, SYSDATETIME())
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("categoryId", req.categoryId())
                .addValue("sku", req.sku().trim().toUpperCase())
                .addValue("barcode", req.barcode() != null && !req.barcode().isBlank() ? req.barcode().trim() : req.sku().trim().toUpperCase())
                .addValue("partName", req.partName().trim())
                .addValue("brand", req.brand() != null ? req.brand().trim() : "-")
                .addValue("compatibleMotors", req.compatibleMotors() != null ? req.compatibleMotors().trim() : "Universal")
                .addValue("purchasePrice", req.purchasePrice())
                .addValue("sellingPrice", req.sellingPrice())
                .addValue("stockQty", req.stockQty())
                .addValue("minStockQty", req.minStockQty())
                .addValue("rackLocation", req.rackLocation() != null ? req.rackLocation().trim() : "-")
                .addValue("active", req.active() == null || req.active()), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void updateSparepart(int partId, SaveSparepartRequest req) {
        String sql = """
                UPDATE dbo.ms_spareparts
                SET category_id = :categoryId, sku = :sku, barcode = :barcode, part_name = :partName,
                    brand = :brand, compatible_motors = :compatibleMotors,
                    purchase_price = :purchasePrice, selling_price = :sellingPrice,
                    stock_qty = :stockQty, min_stock_qty = :minStockQty,
                    rack_location = :rackLocation, is_active = :active
                WHERE part_id = :partId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("partId", partId)
                .addValue("categoryId", req.categoryId())
                .addValue("sku", req.sku().trim().toUpperCase())
                .addValue("barcode", req.barcode() != null && !req.barcode().isBlank() ? req.barcode().trim() : req.sku().trim().toUpperCase())
                .addValue("partName", req.partName().trim())
                .addValue("brand", req.brand() != null ? req.brand().trim() : "-")
                .addValue("compatibleMotors", req.compatibleMotors() != null ? req.compatibleMotors().trim() : "Universal")
                .addValue("purchasePrice", req.purchasePrice())
                .addValue("sellingPrice", req.sellingPrice())
                .addValue("stockQty", req.stockQty())
                .addValue("minStockQty", req.minStockQty())
                .addValue("rackLocation", req.rackLocation() != null ? req.rackLocation().trim() : "-")
                .addValue("active", req.active() == null || req.active()));
    }

    public int insertPartPurchaseHeader(String invoiceNumber, String supplierName, LocalDate purchaseDate,
                                        BigDecimal totalAmount, String notes, int receivedBy) {
        String sql = """
                INSERT INTO dbo.tr_part_purchases
                    (invoice_number, supplier_name, purchase_date, total_amount, notes, received_by, created_at)
                VALUES
                    (:invoiceNumber, :supplierName, :purchaseDate, :totalAmount, :notes, :receivedBy, SYSDATETIME())
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("invoiceNumber", invoiceNumber)
                .addValue("supplierName", supplierName)
                .addValue("purchaseDate", purchaseDate)
                .addValue("totalAmount", totalAmount)
                .addValue("notes", notes != null ? notes : "")
                .addValue("receivedBy", receivedBy), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void insertPartPurchaseItem(int purchaseId, int partId, int qtyReceived, BigDecimal unitCostPrice, BigDecimal subtotal) {
        String sql = """
                INSERT INTO dbo.tr_part_purchase_items
                    (purchase_id, part_id, qty_received, unit_cost_price, subtotal)
                VALUES
                    (:purchaseId, :partId, :qtyReceived, :unitCostPrice, :subtotal)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("purchaseId", purchaseId)
                .addValue("partId", partId)
                .addValue("qtyReceived", qtyReceived)
                .addValue("unitCostPrice", unitCostPrice)
                .addValue("subtotal", subtotal));
    }

    public List<InboundPurchaseDto> findRecentPurchases(int limit) {
        String sql = """
                SELECT TOP (:limit) p.purchase_id, p.invoice_number, p.supplier_name, p.purchase_date,
                       p.total_amount, ISNULL(p.notes, N'') AS notes, p.received_by,
                       u.full_name AS received_by_name, p.created_at
                FROM dbo.tr_part_purchases p
                INNER JOIN dbo.ms_users u ON u.user_id = p.received_by
                ORDER BY p.created_at DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new InboundPurchaseDto(
                rs.getInt("purchase_id"),
                rs.getString("invoice_number"),
                rs.getString("supplier_name"),
                rs.getDate("purchase_date").toLocalDate(),
                rs.getBigDecimal("total_amount"),
                rs.getString("notes"),
                rs.getInt("received_by"),
                rs.getString("received_by_name"),
                rs.getTimestamp("created_at").toLocalDateTime()
        ));
    }

    public List<StockMovementDto> findRecentMovements(int limit) {
        String sql = """
                SELECT TOP (:limit) m.movement_id, m.part_id, sp.sku, sp.part_name, m.movement_type,
                       m.qty_change, m.qty_before, m.qty_after, m.unit_cost_price, m.ref_no,
                       ISNULL(m.notes, N'') AS notes, u.full_name AS created_by_name, m.created_at
                FROM dbo.tr_stock_movements m
                INNER JOIN dbo.ms_spareparts sp ON sp.part_id = m.part_id
                INNER JOIN dbo.ms_users u ON u.user_id = m.created_by
                ORDER BY m.created_at DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("limit", limit), (rs, rowNum) -> new StockMovementDto(
                rs.getInt("movement_id"),
                rs.getInt("part_id"),
                rs.getString("sku"),
                rs.getString("part_name"),
                rs.getString("movement_type"),
                rs.getInt("qty_change"),
                rs.getInt("qty_before"),
                rs.getInt("qty_after"),
                rs.getBigDecimal("unit_cost_price"),
                rs.getString("ref_no"),
                rs.getString("notes"),
                rs.getString("created_by_name"),
                rs.getTimestamp("created_at").toLocalDateTime()
        ));
    }
}
