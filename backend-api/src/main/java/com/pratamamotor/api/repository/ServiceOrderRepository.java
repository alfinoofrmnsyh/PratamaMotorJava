package com.pratamamotor.api.repository;

import com.pratamamotor.api.model.InventoryModels.SaveServiceCatalogRequest;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceCatalogDto;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceOrderDto;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceOrderItemDto;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Repository
public class ServiceOrderRepository {

    private final NamedParameterJdbcTemplate jdbc;

    private static final RowMapper<ServiceCatalogDto> SERVICE_CATALOG_MAPPER = (rs, rowNum) -> new ServiceCatalogDto(
            rs.getInt("service_id"),
            rs.getString("service_code"),
            rs.getString("service_name"),
            rs.getString("category_label"),
            rs.getBigDecimal("standard_fee"),
            rs.getBigDecimal("mechanic_commission_pct"),
            rs.getBigDecimal("commission_amount"),
            rs.getInt("estimated_minutes"),
            rs.getBoolean("is_active")
    );

    public ServiceOrderRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ServiceCatalogDto> findServiceCatalog(boolean activeOnly) {
        String sql = """
                SELECT service_id, service_code, service_name, category_label, standard_fee,
                       mechanic_commission_pct, commission_amount, estimated_minutes, is_active
                FROM dbo.ms_service_catalog
                WHERE (:activeOnly = 0 OR is_active = 1)
                ORDER BY category_label ASC, service_name ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("activeOnly", activeOnly ? 1 : 0), SERVICE_CATALOG_MAPPER);
    }

    public Optional<ServiceCatalogDto> findServiceById(int serviceId) {
        String sql = """
                SELECT service_id, service_code, service_name, category_label, standard_fee,
                       mechanic_commission_pct, commission_amount, estimated_minutes, is_active
                FROM dbo.ms_service_catalog
                WHERE service_id = :serviceId
                """;
        return jdbc.query(sql, new MapSqlParameterSource("serviceId", serviceId), SERVICE_CATALOG_MAPPER)
                .stream().findFirst();
    }

    public int createServiceCatalog(SaveServiceCatalogRequest req, BigDecimal resolvedCommissionAmount) {
        String sql = """
                INSERT INTO dbo.ms_service_catalog
                    (service_code, service_name, category_label, standard_fee, mechanic_commission_pct,
                     commission_amount, estimated_minutes, is_active)
                VALUES
                    (:code, :name, :cat, :fee, :pct, :commAmt, :estMin, :active)
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("code", req.serviceCode().trim().toUpperCase())
                .addValue("name", req.serviceName().trim())
                .addValue("cat", req.categoryLabel().trim())
                .addValue("fee", req.standardFee())
                .addValue("pct", req.mechanicCommissionPct())
                .addValue("commAmt", resolvedCommissionAmount)
                .addValue("estMin", req.estimatedMinutes())
                .addValue("active", req.active() == null || req.active()), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void updateServiceCatalog(int serviceId, SaveServiceCatalogRequest req, BigDecimal resolvedCommissionAmount) {
        String sql = """
                UPDATE dbo.ms_service_catalog
                SET service_code = :code, service_name = :name, category_label = :cat,
                    standard_fee = :fee, mechanic_commission_pct = :pct, commission_amount = :commAmt,
                    estimated_minutes = :estMin, is_active = :active
                WHERE service_id = :serviceId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("serviceId", serviceId)
                .addValue("code", req.serviceCode().trim().toUpperCase())
                .addValue("name", req.serviceName().trim())
                .addValue("cat", req.categoryLabel().trim())
                .addValue("fee", req.standardFee())
                .addValue("pct", req.mechanicCommissionPct())
                .addValue("commAmt", resolvedCommissionAmount)
                .addValue("estMin", req.estimatedMinutes())
                .addValue("active", req.active() == null || req.active()));
    }

    public List<ServiceOrderDto> findServiceOrders(String statusFilter, String search, int limit) {
        String cleanStatus = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase();
        String cleanSearch = search == null ? "" : search.trim();
        String sql = """
                SELECT TOP (:limit)
                       o.spk_id, o.spk_number, o.order_date, o.plate_number, o.customer_name,
                       ISNULL(o.customer_phone, N'') AS customer_phone, o.motor_model, o.current_km,
                       o.next_service_km, ISNULL(o.complaint_notes, N'') AS complaint_notes,
                       o.mechanic_id, m.full_name AS mechanic_name, o.status,
                       o.labor_subtotal, o.parts_subtotal, o.discount_amount, o.grand_total,
                       o.mechanic_commission_total, o.stock_deducted, o.created_by,
                       o.started_at, o.completed_at, o.paid_at, o.updated_at
                FROM dbo.tr_service_orders o
                INNER JOIN dbo.ms_mechanics m ON m.mechanic_id = o.mechanic_id
                WHERE (:status = N'ALL' OR o.status = :status)
                  AND (:search = N'' OR o.spk_number LIKE :pattern OR o.plate_number LIKE :pattern
                       OR o.customer_name LIKE :pattern OR o.motor_model LIKE :pattern)
                ORDER BY o.order_date DESC, o.spk_id DESC
                """;
        return jdbc.query(sql, new MapSqlParameterSource()
                .addValue("limit", limit)
                .addValue("status", cleanStatus)
                .addValue("search", cleanSearch)
                .addValue("pattern", "%" + cleanSearch + "%"), (rs, rowNum) -> mapSpkRow(rs, List.of()));
    }

    public Optional<ServiceOrderDto> findSpkWithItems(int spkId, boolean lockForUpdate) {
        String hint = lockForUpdate ? " WITH (UPDLOCK, ROWLOCK) " : " ";
        String sql = """
                SELECT o.spk_id, o.spk_number, o.order_date, o.plate_number, o.customer_name,
                       ISNULL(o.customer_phone, N'') AS customer_phone, o.motor_model, o.current_km,
                       o.next_service_km, ISNULL(o.complaint_notes, N'') AS complaint_notes,
                       o.mechanic_id, m.full_name AS mechanic_name, o.status,
                       o.labor_subtotal, o.parts_subtotal, o.discount_amount, o.grand_total,
                       o.mechanic_commission_total, o.stock_deducted, o.created_by,
                       o.started_at, o.completed_at, o.paid_at, o.updated_at
                FROM dbo.tr_service_orders o""" + hint + """
                INNER JOIN dbo.ms_mechanics m ON m.mechanic_id = o.mechanic_id
                WHERE o.spk_id = :spkId
                """;
        var headers = jdbc.query(sql, new MapSqlParameterSource("spkId", spkId), (rs, rowNum) -> mapSpkRow(rs, List.of()));
        if (headers.isEmpty()) {
            return Optional.empty();
        }
        ServiceOrderDto h = headers.getFirst();
        List<ServiceOrderItemDto> items = findSpkItems(spkId);
        return Optional.of(new ServiceOrderDto(
                h.spkId(), h.spkNumber(), h.orderDate(), h.plateNumber(), h.customerName(), h.customerPhone(),
                h.motorModel(), h.currentKm(), h.nextServiceKm(), h.complaintNotes(), h.mechanicId(),
                h.mechanicName(), h.status(), h.laborSubtotal(), h.partsSubtotal(), h.discountAmount(),
                h.grandTotal(), h.mechanicCommissionTotal(), h.stockDeducted(), h.createdBy(),
                h.startedAt(), h.completedAt(), h.paidAt(), h.updatedAt(), items
        ));
    }

    public List<ServiceOrderItemDto> findSpkItems(int spkId) {
        String sql = """
                SELECT spk_item_id, spk_id, item_type, service_id, part_id, item_name,
                       qty, unit_cost_price, unit_selling_price, subtotal, commission_amount
                FROM dbo.tr_service_order_items
                WHERE spk_id = :spkId
                ORDER BY spk_item_id ASC
                """;
        return jdbc.query(sql, new MapSqlParameterSource("spkId", spkId), (rs, rowNum) -> new ServiceOrderItemDto(
                rs.getInt("spk_item_id"),
                rs.getInt("spk_id"),
                rs.getString("item_type"),
                (Integer) rs.getObject("service_id"),
                (Integer) rs.getObject("part_id"),
                rs.getString("item_name"),
                rs.getInt("qty"),
                rs.getBigDecimal("unit_cost_price"),
                rs.getBigDecimal("unit_selling_price"),
                rs.getBigDecimal("subtotal"),
                rs.getBigDecimal("commission_amount")
        ));
    }

    public String generateNextSpkNumber() {
        String prefix = "SPK-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        String sql = """
                SELECT ISNULL(MAX(TRY_CAST(RIGHT(spk_number, 4) AS INT)), 0)
                FROM dbo.tr_service_orders WITH (UPDLOCK, HOLDLOCK)
                WHERE spk_number LIKE :prefixPattern
                """;
        Integer maxSeq = jdbc.queryForObject(sql, new MapSqlParameterSource("prefixPattern", prefix + "%"), Integer.class);
        int next = (maxSeq != null ? maxSeq : 0) + 1;
        return prefix + String.format("%04d", next);
    }

    public int insertSpkHeader(String spkNumber, String plateNumber, String customerName, String customerPhone,
                               String motorModel, int currentKm, int nextServiceKm, String complaintNotes,
                               int mechanicId, String status, BigDecimal laborSubtotal, BigDecimal partsSubtotal,
                               BigDecimal discountAmount, BigDecimal grandTotal, BigDecimal commissionTotal,
                               boolean stockDeducted, int createdBy) {
        String sql = """
                INSERT INTO dbo.tr_service_orders
                    (spk_number, order_date, plate_number, customer_name, customer_phone, motor_model,
                     current_km, next_service_km, complaint_notes, mechanic_id, status,
                     labor_subtotal, parts_subtotal, discount_amount, grand_total, mechanic_commission_total,
                     stock_deducted, created_by, updated_at)
                VALUES
                    (:spkNumber, SYSDATETIME(), :plateNumber, :customerName, :customerPhone, :motorModel,
                     :currentKm, :nextServiceKm, :complaintNotes, :mechanicId, :status,
                     :laborSub, :partsSub, :discount, :grandTotal, :commTotal,
                     :stockDeducted, :createdBy, SYSDATETIME())
                """;
        var kh = new GeneratedKeyHolder();
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("spkNumber", spkNumber)
                .addValue("plateNumber", plateNumber)
                .addValue("customerName", customerName)
                .addValue("customerPhone", customerPhone)
                .addValue("motorModel", motorModel)
                .addValue("currentKm", currentKm)
                .addValue("nextServiceKm", nextServiceKm)
                .addValue("complaintNotes", complaintNotes)
                .addValue("mechanicId", mechanicId)
                .addValue("status", status)
                .addValue("laborSub", laborSubtotal)
                .addValue("partsSub", partsSubtotal)
                .addValue("discount", discountAmount)
                .addValue("grandTotal", grandTotal)
                .addValue("commTotal", commissionTotal)
                .addValue("stockDeducted", stockDeducted)
                .addValue("createdBy", createdBy), kh);
        Number key = kh.getKey();
        return key != null ? key.intValue() : 0;
    }

    public void updateSpkHeader(int spkId, String plateNumber, String customerName, String customerPhone,
                                String motorModel, int currentKm, int nextServiceKm, String complaintNotes,
                                int mechanicId, BigDecimal laborSubtotal, BigDecimal partsSubtotal,
                                BigDecimal discountAmount, BigDecimal grandTotal, BigDecimal commissionTotal,
                                boolean stockDeducted) {
        String sql = """
                UPDATE dbo.tr_service_orders
                SET plate_number = :plateNumber, customer_name = :customerName, customer_phone = :customerPhone,
                    motor_model = :motorModel, current_km = :currentKm, next_service_km = :nextServiceKm,
                    complaint_notes = :complaintNotes, mechanic_id = :mechanicId,
                    labor_subtotal = :laborSub, parts_subtotal = :partsSub, discount_amount = :discount,
                    grand_total = :grandTotal, mechanic_commission_total = :commTotal,
                    stock_deducted = :stockDeducted, updated_at = SYSDATETIME()
                WHERE spk_id = :spkId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("spkId", spkId)
                .addValue("plateNumber", plateNumber)
                .addValue("customerName", customerName)
                .addValue("customerPhone", customerPhone)
                .addValue("motorModel", motorModel)
                .addValue("currentKm", currentKm)
                .addValue("nextServiceKm", nextServiceKm)
                .addValue("complaintNotes", complaintNotes)
                .addValue("mechanicId", mechanicId)
                .addValue("laborSub", laborSubtotal)
                .addValue("partsSub", partsSubtotal)
                .addValue("discount", discountAmount)
                .addValue("grandTotal", grandTotal)
                .addValue("commTotal", commissionTotal)
                .addValue("stockDeducted", stockDeducted));
    }

    public void deleteSpkItems(int spkId) {
        jdbc.update("DELETE FROM dbo.tr_service_order_items WHERE spk_id = :spkId",
                new MapSqlParameterSource("spkId", spkId));
    }

    public void insertSpkItem(int spkId, String itemType, Integer serviceId, Integer partId,
                              String itemName, int qty, BigDecimal unitCostPrice, BigDecimal unitSellingPrice,
                              BigDecimal subtotal, BigDecimal commissionAmount) {
        String sql = """
                INSERT INTO dbo.tr_service_order_items
                    (spk_id, item_type, service_id, part_id, item_name, qty,
                     unit_cost_price, unit_selling_price, subtotal, commission_amount)
                VALUES
                    (:spkId, :itemType, :serviceId, :partId, :itemName, :qty,
                     :unitCost, :unitSell, :subtotal, :comm)
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("spkId", spkId)
                .addValue("itemType", itemType)
                .addValue("serviceId", serviceId)
                .addValue("partId", partId)
                .addValue("itemName", itemName)
                .addValue("qty", qty)
                .addValue("unitCost", unitCostPrice)
                .addValue("unitSell", unitSellingPrice)
                .addValue("subtotal", subtotal)
                .addValue("comm", commissionAmount));
    }

    public void updateSpkStatus(int spkId, String targetStatus, Boolean stockDeductedFlag) {
        String sql = """
                UPDATE dbo.tr_service_orders
                SET status = :status,
                    stock_deducted = COALESCE(:stockDeducted, stock_deducted),
                    started_at = CASE WHEN :status = N'DIKERJAKAN' AND started_at IS NULL THEN SYSDATETIME() ELSE started_at END,
                    completed_at = CASE WHEN :status = N'SELESAI' AND completed_at IS NULL THEN SYSDATETIME() ELSE completed_at END,
                    paid_at = CASE WHEN :status = N'LUNAS' THEN SYSDATETIME() ELSE paid_at END,
                    updated_at = SYSDATETIME()
                WHERE spk_id = :spkId
                """;
        jdbc.update(sql, new MapSqlParameterSource()
                .addValue("spkId", spkId)
                .addValue("status", targetStatus)
                .addValue("stockDeducted", stockDeductedFlag));
    }

    private ServiceOrderDto mapSpkRow(java.sql.ResultSet rs, List<ServiceOrderItemDto> items) throws java.sql.SQLException {
        return new ServiceOrderDto(
                rs.getInt("spk_id"),
                rs.getString("spk_number"),
                toLocalDateTime(rs.getTimestamp("order_date")),
                rs.getString("plate_number"),
                rs.getString("customer_name"),
                rs.getString("customer_phone"),
                rs.getString("motor_model"),
                rs.getInt("current_km"),
                rs.getInt("next_service_km"),
                rs.getString("complaint_notes"),
                rs.getInt("mechanic_id"),
                rs.getString("mechanic_name"),
                rs.getString("status"),
                rs.getBigDecimal("labor_subtotal"),
                rs.getBigDecimal("parts_subtotal"),
                rs.getBigDecimal("discount_amount"),
                rs.getBigDecimal("grand_total"),
                rs.getBigDecimal("mechanic_commission_total"),
                rs.getBoolean("stock_deducted"),
                rs.getInt("created_by"),
                toLocalDateTime(rs.getTimestamp("started_at")),
                toLocalDateTime(rs.getTimestamp("completed_at")),
                toLocalDateTime(rs.getTimestamp("paid_at")),
                toLocalDateTime(rs.getTimestamp("updated_at")),
                items
        );
    }

    private static LocalDateTime toLocalDateTime(Timestamp ts) {
        return ts != null ? ts.toLocalDateTime() : null;
    }
}
