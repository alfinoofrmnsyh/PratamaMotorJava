package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.InventoryModels.*;
import com.pratamamotor.api.repository.InboundAndHppRepository;
import com.pratamamotor.api.repository.SparepartRepository;
import com.pratamamotor.api.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class InboundService {

    private final InboundAndHppRepository inboundRepo;
    private final SparepartRepository sparepartRepo;
    private final UserRepository userRepo;

    public InboundService(
            InboundAndHppRepository inboundRepo,
            SparepartRepository sparepartRepo,
            UserRepository userRepo
    ) {
        this.inboundRepo = inboundRepo;
        this.sparepartRepo = sparepartRepo;
        this.userRepo = userRepo;
    }

    public List<StockInboundDto> getRecentInbounds() {
        return inboundRepo.findRecentInbounds(120);
    }

    public List<HppPriceHistoryDto> getHppHistory(boolean unacknowledgedOnly) {
        return inboundRepo.findHppHistory(unacknowledgedOnly, 150);
    }

    @Transactional
    public List<StockInboundDto> recordStockInbound(StockInboundRequest req) {
        var principal = SecurityUtils.currentPrincipal();
        int userId = principal.userId();
        String actorName = principal.fullName();
        LocalDate inDate = req.inboundDate() != null ? req.inboundDate() : LocalDate.now();
        String invNo = req.invoiceNumber().trim().toUpperCase();
        String supplier = req.supplierName().trim();

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (StockInboundItemRequest item : req.items()) {
            totalAmount = totalAmount.add(item.newHpp().multiply(BigDecimal.valueOf(item.qtyReceived())));
        }

        int purchaseId = sparepartRepo.insertPartPurchaseHeader(
                invNo, supplier, inDate, totalAmount, req.notes(), userId);

        List<String> hppChanges = new ArrayList<>();

        for (StockInboundItemRequest item : req.items()) {
            SparepartDto before = sparepartRepo.findById(item.partId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,
                            "Sparepart ID " + item.partId() + " tidak ditemukan."));

            BigDecimal oldHpp = before.purchasePrice();
            BigDecimal newHpp = item.newHpp();
            BigDecimal sub = newHpp.multiply(BigDecimal.valueOf(item.qtyReceived()));

            sparepartRepo.insertPartPurchaseItem(purchaseId, item.partId(), item.qtyReceived(), newHpp, sub);
            sparepartRepo.addStockAtomic(
                    item.partId(),
                    item.qtyReceived(),
                    newHpp,
                    "INBOUND_PURCHASE",
                    invNo,
                    "Barang masuk supplier: " + supplier,
                    userId
            );

            inboundRepo.insertStockInbound(
                    invNo, inDate, supplier,
                    before.partId(), before.sku(), before.partName(),
                    item.qtyReceived(), oldHpp, newHpp, sub,
                    req.notes(), userId
            );

            if (newHpp.compareTo(oldHpp) != 0) {
                String supplierNote = supplier + " • Faktur " + invNo
                        + (req.notes() != null && !req.notes().isBlank() ? " (" + req.notes().trim() + ")" : "");
                inboundRepo.insertHppPriceHistory(
                        before.partId(), before.sku(), before.partName(),
                        oldHpp, newHpp, supplierNote, actorName
                );
                hppChanges.add(before.sku() + ": " + oldHpp + " -> " + newHpp);
            }
        }

        userRepo.insertAuditTrail(
                "tr_stock_inbound",
                invNo,
                "STOCK_INBOUND",
                "",
                "Supplier=" + supplier + "; Total=" + totalAmount
                        + (hppChanges.isEmpty() ? "" : "; PerubahanHPP=" + String.join(", ", hppChanges)),
                userId,
                "API-CLIENT"
        );

        return inboundRepo.findRecentInbounds(req.items().size());
    }

    @Transactional
    public void acknowledgeHppChange(int historyId) {
        int updated = inboundRepo.acknowledgeHppHistory(historyId);
        if (updated <= 0) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Riwayat perubahan HPP tidak ditemukan.");
        }
        var principal = SecurityUtils.currentPrincipal();
        userRepo.insertAuditTrail(
                "tr_hpp_price_history",
                String.valueOf(historyId),
                "HPP_ACKNOWLEDGED",
                "0",
                "1 (Dicek oleh " + principal.fullName() + ")",
                principal.userId(),
                "API-CLIENT"
        );
    }
}
