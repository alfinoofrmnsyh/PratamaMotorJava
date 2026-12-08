package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import com.pratamamotor.api.model.InventoryModels.SparepartDto;
import com.pratamamotor.api.model.ServiceOrderModels.*;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class ServiceOrderService {

    private static final Set<String> ALLOWED_TRANSITIONS = Set.of("DIKERJAKAN", "SELESAI", "BATAL");

    private final ServiceOrderRepository spkRepository;
    private final AttendanceRepository attendanceRepository;
    private final SparepartRepository sparepartRepository;
    private final UserRepository userRepository;

    public ServiceOrderService(
            ServiceOrderRepository spkRepository,
            AttendanceRepository attendanceRepository,
            SparepartRepository sparepartRepository,
            UserRepository userRepository
    ) {
        this.spkRepository = spkRepository;
        this.attendanceRepository = attendanceRepository;
        this.sparepartRepository = sparepartRepository;
        this.userRepository = userRepository;
    }

    public List<ServiceOrderDto> getServiceOrders(String status, String search, int limit) {
        return spkRepository.findServiceOrders(status, search, Math.clamp(limit, 1, 300));
    }

    public List<ServiceOrderDto> getReadyToPaySpks() {
        return spkRepository.findServiceOrders("SELESAI", "", 150);
    }

    public ServiceOrderDto getServiceOrderDetail(int spkId) {
        return spkRepository.findSpkWithItems(spkId, false)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SPK tidak ditemukan."));
    }

    public List<ServiceCatalogDto> getServiceCatalog(boolean activeOnly) {
        return spkRepository.findServiceCatalog(activeOnly);
    }

    @Transactional
    public ServiceOrderDto saveServiceOrder(SaveSpkRequest req) {
        BigDecimal reqDiscount = req.discountAmount() != null ? req.discountAmount() : BigDecimal.ZERO;
        if (reqDiscount.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException("Diskon tidak boleh bernilai negatif.");
        }

        MechanicDto mechanic = attendanceRepository.findMechanicById(req.mechanicId())
                .orElseThrow(() -> new BusinessException("Mekanik tidak ditemukan."));
        if (!mechanic.active()) {
            throw new BusinessException("Mekanik '" + mechanic.fullName() + "' berstatus nonaktif.");
        }

        boolean isEdit = req.spkId() != null && req.spkId() > 0;
        ServiceOrderDto existing = null;
        if (isEdit) {
            existing = spkRepository.findSpkWithItems(req.spkId(), true)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SPK tidak ditemukan."));
            if ("LUNAS".equals(existing.status()) || "BATAL".equals(existing.status())) {
                throw new BusinessException("SPK berstatus " + existing.status() + " tidak dapat diubah lagi.");
            }
            if (existing.mechanicId() != req.mechanicId()
                    && !attendanceRepository.isMechanicPresentOnDate(req.mechanicId(), LocalDate.now())) {
                throw new BusinessException("Mekanik '" + mechanic.fullName() + "' belum berstatus HADIR hari ini.");
            }
        } else {
            if (!attendanceRepository.isMechanicPresentOnDate(req.mechanicId(), LocalDate.now())) {
                throw new BusinessException("Mekanik '" + mechanic.fullName() + "' belum berstatus HADIR hari ini.");
            }
        }

        int userId = SecurityUtils.currentUserId();
        String spkNumber = isEdit ? existing.spkNumber() : spkRepository.generateNextSpkNumber();
        String cleanPlate = req.plateNumber().trim().toUpperCase();

        if (isEdit && existing.stockDeducted()) {
            for (ServiceOrderItemDto oldItem : existing.items()) {
                if ("PART".equalsIgnoreCase(oldItem.itemType()) && oldItem.partId() != null) {
                    sparepartRepository.addStockAtomic(
                            oldItem.partId(),
                            oldItem.qty(),
                            null,
                            "SPK_RETURN",
                            spkNumber,
                            "Penyesuaian item sparepart SPK",
                            userId
                    );
                }
            }
        }

        record ComputedLine(
                String itemType, Integer serviceId, Integer partId, String itemName,
                int qty, BigDecimal unitCost, BigDecimal unitSell, BigDecimal subtotal, BigDecimal commission
        ) {}

        List<ComputedLine> lines = new ArrayList<>();
        BigDecimal laborSub = BigDecimal.ZERO;
        BigDecimal partsSub = BigDecimal.ZERO;
        BigDecimal commTotal = BigDecimal.ZERO;

        for (SaveSpkItemRequest itemReq : req.items()) {
            String type = itemReq.itemType().trim().toUpperCase();
            int qty = Math.max(1, itemReq.qty());

            if ("SERVICE".equals(type)) {
                if (itemReq.serviceId() == null) {
                    throw new BusinessException("ID jasa servis wajib diisi untuk item bertipe SERVICE.");
                }
                ServiceCatalogDto svc = spkRepository.findServiceById(itemReq.serviceId())
                        .orElseThrow(() -> new BusinessException("Jasa servis ID " + itemReq.serviceId() + " tidak ditemukan."));
                BigDecimal unitSell = (itemReq.unitSellingPrice() != null && itemReq.unitSellingPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? itemReq.unitSellingPrice() : svc.standardFee();
                BigDecimal pct = svc.mechanicCommissionPct().compareTo(BigDecimal.ZERO) > 0
                        ? svc.mechanicCommissionPct() : mechanic.defaultCommissionPct();
                BigDecimal perUnitComm = svc.commissionAmount().compareTo(BigDecimal.ZERO) > 0
                        ? svc.commissionAmount()
                        : unitSell.multiply(pct).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                BigDecimal lineComm = perUnitComm.multiply(BigDecimal.valueOf(qty));
                BigDecimal lineSub = unitSell.multiply(BigDecimal.valueOf(qty));

                laborSub = laborSub.add(lineSub);
                commTotal = commTotal.add(lineComm);
                lines.add(new ComputedLine("SERVICE", svc.serviceId(), null, svc.serviceName(),
                        qty, BigDecimal.ZERO, unitSell, lineSub, lineComm));
            } else if ("PART".equals(type)) {
                if (itemReq.partId() == null) {
                    throw new BusinessException("ID sparepart wajib diisi untuk item bertipe PART.");
                }
                SparepartDto deducted = sparepartRepository.deductStockAtomic(
                        itemReq.partId(),
                        qty,
                        "SPK_RESERVE",
                        spkNumber,
                        "Pemakaian SPK " + cleanPlate,
                        userId
                );
                BigDecimal unitSell = (itemReq.unitSellingPrice() != null && itemReq.unitSellingPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? itemReq.unitSellingPrice() : deducted.sellingPrice();
                BigDecimal lineSub = unitSell.multiply(BigDecimal.valueOf(qty));

                partsSub = partsSub.add(lineSub);
                lines.add(new ComputedLine("PART", null, deducted.partId(), deducted.partName(),
                        qty, deducted.purchasePrice(), unitSell, lineSub, BigDecimal.ZERO));
            } else {
                throw new BusinessException("Tipe item SPK tidak valid: " + itemReq.itemType() + " (harus SERVICE atau PART).");
            }
        }

        BigDecimal grossTotal = laborSub.add(partsSub);
        BigDecimal netDiscount = reqDiscount.min(grossTotal);
        BigDecimal grandTotal = grossTotal.subtract(netDiscount).max(BigDecimal.ZERO);
        int currentKm = Math.max(0, req.currentKm());
        int nextKm = Math.max(currentKm, req.nextServiceKm());

        int savedSpkId;
        if (isEdit) {
            savedSpkId = req.spkId();
            spkRepository.updateSpkHeader(
                    savedSpkId, cleanPlate, req.customerName().trim(),
                    req.customerPhone() != null ? req.customerPhone().trim() : "",
                    req.motorModel().trim(), currentKm, nextKm,
                    req.complaintNotes() != null ? req.complaintNotes().trim() : "",
                    req.mechanicId(), laborSub, partsSub, netDiscount, grandTotal, commTotal, true
            );
            spkRepository.deleteSpkItems(savedSpkId);
        } else {
            savedSpkId = spkRepository.insertSpkHeader(
                    spkNumber, cleanPlate, req.customerName().trim(),
                    req.customerPhone() != null ? req.customerPhone().trim() : "",
                    req.motorModel().trim(), currentKm, nextKm,
                    req.complaintNotes() != null ? req.complaintNotes().trim() : "",
                    req.mechanicId(), "MENUNGGU", laborSub, partsSub, netDiscount, grandTotal, commTotal,
                    true, userId
            );
        }

        for (ComputedLine line : lines) {
            spkRepository.insertSpkItem(savedSpkId, line.itemType(), line.serviceId(), line.partId(),
                    line.itemName(), line.qty(), line.unitCost(), line.unitSell(), line.subtotal(), line.commission());
        }

        userRepository.insertAuditTrail(
                "tr_service_orders",
                spkNumber,
                isEdit ? "SPK_UPDATED" : "SPK_CREATED",
                "",
                "Plat=" + cleanPlate + "; Mekanik=" + mechanic.fullName() + "; Total=" + grandTotal,
                userId,
                "API-CLIENT"
        );

        return spkRepository.findSpkWithItems(savedSpkId, false).orElseThrow();
    }

    @Transactional
    public ServiceOrderDto transitionStatus(int spkId, String targetStatus) {
        String cleanTarget = targetStatus.trim().toUpperCase();
        if (!ALLOWED_TRANSITIONS.contains(cleanTarget)) {
            throw new BusinessException("Status target harus DIKERJAKAN, SELESAI, atau BATAL.");
        }

        ServiceOrderDto order = spkRepository.findSpkWithItems(spkId, true)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "SPK tidak ditemukan."));

        if ("LUNAS".equals(order.status()) || "BATAL".equals(order.status())) {
            throw new BusinessException("SPK berstatus " + order.status() + " tidak dapat diubah.");
        }
        if ("DIKERJAKAN".equals(cleanTarget) && !"MENUNGGU".equals(order.status())) {
            throw new BusinessException("Hanya SPK berstatus MENUNGGU yang dapat dimulai.");
        }
        if ("SELESAI".equals(cleanTarget)
                && !"DIKERJAKAN".equals(order.status()) && !"MENUNGGU".equals(order.status())) {
            throw new BusinessException("Status SPK tidak valid untuk diselesaikan.");
        }

        int userId = SecurityUtils.currentUserId();
        Boolean stockDeductedFlag = null;
        if ("BATAL".equals(cleanTarget) && order.stockDeducted()) {
            for (ServiceOrderItemDto item : order.items()) {
                if ("PART".equalsIgnoreCase(item.itemType()) && item.partId() != null) {
                    sparepartRepository.addStockAtomic(
                            item.partId(),
                            item.qty(),
                            null,
                            "SPK_RETURN",
                            order.spkNumber(),
                            "Pembatalan SPK - stok dikembalikan ke rak",
                            userId
                    );
                }
            }
            stockDeductedFlag = false;
        }

        spkRepository.updateSpkStatus(spkId, cleanTarget, stockDeductedFlag);
        userRepository.insertAuditTrail(
                "tr_service_orders",
                order.spkNumber(),
                "SPK_STATUS_" + cleanTarget,
                order.status(),
                cleanTarget,
                userId,
                "API-CLIENT"
        );

        return spkRepository.findSpkWithItems(spkId, false).orElseThrow();
    }
}
