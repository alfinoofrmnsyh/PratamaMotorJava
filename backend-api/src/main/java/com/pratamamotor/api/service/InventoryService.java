package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import com.pratamamotor.api.model.AuthModels.UserInfo;
import com.pratamamotor.api.model.InventoryModels.*;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceCatalogDto;
import com.pratamamotor.api.repository.AttendanceRepository;
import com.pratamamotor.api.repository.ServiceOrderRepository;
import com.pratamamotor.api.repository.SparepartRepository;
import com.pratamamotor.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
public class InventoryService {

    private static final Set<String> VALID_ROLES = Set.of("ADMIN", "SERVICE_ADVISOR", "CASHIER");

    private final SparepartRepository sparepartRepository;
    private final ServiceOrderRepository serviceOrderRepository;
    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;

    public InventoryService(
            SparepartRepository sparepartRepository,
            ServiceOrderRepository serviceOrderRepository,
            AttendanceRepository attendanceRepository,
            UserRepository userRepository
    ) {
        this.sparepartRepository = sparepartRepository;
        this.serviceOrderRepository = serviceOrderRepository;
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
    }

    public List<CategoryDto> getCategories() {
        return sparepartRepository.findAllCategories();
    }

    public List<SparepartDto> getSpareparts(String search, Integer categoryId, boolean lowStockOnly, boolean activeOnly) {
        return sparepartRepository.findSpareparts(search, categoryId, lowStockOnly, activeOnly);
    }

    public SparepartDto findByBarcodeOrSku(String code) {
        return sparepartRepository.findByBarcodeOrSku(code)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                        "Sparepart dengan barcode/SKU '" + code + "' tidak ditemukan."));
    }

    @Transactional
    public SparepartDto saveSparepart(SaveSparepartRequest req) {
        int userId = SecurityUtils.currentUserId();
        int partId;
        if (req.partId() != null && req.partId() > 0) {
            partId = req.partId();
            sparepartRepository.findById(partId)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Sparepart tidak ditemukan."));
            sparepartRepository.updateSparepart(partId, req);
            userRepository.insertAuditTrail("ms_spareparts", String.valueOf(partId), "SPAREPART_UPDATED",
                    "", "SKU=" + req.sku() + "; Nama=" + req.partName(), userId, "API-CLIENT");
        } else {
            partId = sparepartRepository.createSparepart(req);
            userRepository.insertAuditTrail("ms_spareparts", String.valueOf(partId), "SPAREPART_CREATED",
                    "", "SKU=" + req.sku() + "; Nama=" + req.partName(), userId, "API-CLIENT");
        }
        return sparepartRepository.findById(partId).orElseThrow();
    }

    @Transactional
    public InboundPurchaseDto recordInboundPurchase(InboundPurchaseRequest req) {
        int userId = SecurityUtils.currentUserId();
        LocalDate pDate = req.purchaseDate() != null ? req.purchaseDate() : LocalDate.now();
        String invNo = req.invoiceNumber().trim().toUpperCase();

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (InboundPurchaseItemRequest item : req.items()) {
            totalAmount = totalAmount.add(item.unitCostPrice().multiply(BigDecimal.valueOf(item.qtyReceived())));
        }

        int purchaseId = sparepartRepository.insertPartPurchaseHeader(
                invNo, req.supplierName().trim(), pDate, totalAmount, req.notes(), userId);

        for (InboundPurchaseItemRequest item : req.items()) {
            BigDecimal sub = item.unitCostPrice().multiply(BigDecimal.valueOf(item.qtyReceived()));
            sparepartRepository.insertPartPurchaseItem(purchaseId, item.partId(), item.qtyReceived(), item.unitCostPrice(), sub);
            sparepartRepository.addStockAtomic(
                    item.partId(),
                    item.qtyReceived(),
                    item.unitCostPrice(),
                    "INBOUND_PURCHASE",
                    invNo,
                    "Barang masuk supplier: " + req.supplierName().trim(),
                    userId
            );
        }

        userRepository.insertAuditTrail(
                "tr_part_purchases",
                invNo,
                "INBOUND_PURCHASE",
                "",
                "Supplier=" + req.supplierName().trim() + "; Total=" + totalAmount,
                userId,
                "API-CLIENT"
        );

        return sparepartRepository.findRecentPurchases(10).stream()
                .filter(p -> p.purchaseId() == purchaseId)
                .findFirst()
                .orElseThrow();
    }

    public List<InboundPurchaseDto> getRecentPurchases() {
        return sparepartRepository.findRecentPurchases(50);
    }

    public List<StockMovementDto> getRecentStockMovements() {
        return sparepartRepository.findRecentMovements(100);
    }

    @Transactional
    public ServiceCatalogDto saveServiceCatalog(SaveServiceCatalogRequest req) {
        BigDecimal commAmt = (req.commissionAmount() != null && req.commissionAmount().compareTo(BigDecimal.ZERO) > 0)
                ? req.commissionAmount()
                : req.standardFee().multiply(req.mechanicCommissionPct())
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);

        int id;
        if (req.serviceId() != null && req.serviceId() > 0) {
            id = req.serviceId();
            serviceOrderRepository.findServiceById(id)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Jasa servis tidak ditemukan."));
            serviceOrderRepository.updateServiceCatalog(id, req, commAmt);
        } else {
            id = serviceOrderRepository.createServiceCatalog(req, commAmt);
        }
        return serviceOrderRepository.findServiceById(id).orElseThrow();
    }

    public List<MechanicDto> getMechanics(boolean activeOnly) {
        return attendanceRepository.findAllMechanics(activeOnly);
    }

    @Transactional
    public MechanicDto saveMechanic(SaveMechanicRequest req) {
        int id;
        if (req.mechanicId() != null && req.mechanicId() > 0) {
            id = req.mechanicId();
            attendanceRepository.findMechanicById(id)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Mekanik tidak ditemukan."));
            attendanceRepository.updateMechanic(
                    id, req.mechanicCode().trim().toUpperCase(), req.fullName().trim(),
                    req.specialty().trim(), req.phone() != null ? req.phone().trim() : "",
                    req.defaultCommissionPct(), req.active() == null || req.active());
        } else {
            id = attendanceRepository.createMechanic(
                    req.mechanicCode().trim().toUpperCase(), req.fullName().trim(),
                    req.specialty().trim(), req.phone() != null ? req.phone().trim() : "",
                    req.defaultCommissionPct(), req.active() == null || req.active());
        }
        return attendanceRepository.findMechanicById(id).orElseThrow();
    }

    public List<UserInfo> getUsers() {
        return userRepository.findAllUsers();
    }

    @Transactional
    public UserInfo saveUser(SaveUserRequest req) {
        String role = req.role().trim().toUpperCase();
        if (!VALID_ROLES.contains(role)) {
            throw new BusinessException("Role harus ADMIN, SERVICE_ADVISOR, atau CASHIER.");
        }
        boolean active = req.active() == null || req.active();
        int id;
        if (req.userId() != null && req.userId() > 0) {
            id = req.userId();
            userRepository.findInfoById(id)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Pengguna tidak ditemukan."));
            String hash = (req.password() != null && !req.password().isBlank())
                    ? AuthService.sha256Hex(req.password()) : null;
            userRepository.updateUser(id, req.username().trim(), hash, req.fullName().trim(), role, active);
        } else {
            if (req.password() == null || req.password().isBlank()) {
                throw new BusinessException("Password wajib diisi untuk pengguna baru.");
            }
            id = userRepository.createUser(req.username().trim(), AuthService.sha256Hex(req.password()),
                    req.fullName().trim(), role, active);
        }
        return userRepository.findInfoById(id).orElseThrow();
    }
}
