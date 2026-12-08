package com.pratamamotor.api.service;

import com.pratamamotor.api.config.BusinessException;
import com.pratamamotor.api.config.SecurityUtils;
import com.pratamamotor.api.model.AttendanceModels.MechanicDto;
import com.pratamamotor.api.model.InventoryModels.SparepartDto;
import com.pratamamotor.api.model.PosModels.*;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceCatalogDto;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceOrderDto;
import com.pratamamotor.api.model.ServiceOrderModels.ServiceOrderItemDto;
import com.pratamamotor.api.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class PosService {

    private static final Set<String> VALID_PAYMENT_METHODS = Set.of("CASH", "QRIS", "DEBIT", "TEMPO");
    private static final Set<String> VALID_INSTALLMENT_METHODS = Set.of("CASH", "QRIS", "DEBIT");

    private final PosRepository posRepository;
    private final ServiceOrderRepository spkRepository;
    private final SparepartRepository sparepartRepository;
    private final AttendanceRepository attendanceRepository;
    private final UserRepository userRepository;

    public PosService(
            PosRepository posRepository,
            ServiceOrderRepository spkRepository,
            SparepartRepository sparepartRepository,
            AttendanceRepository attendanceRepository,
            UserRepository userRepository
    ) {
        this.posRepository = posRepository;
        this.spkRepository = spkRepository;
        this.sparepartRepository = sparepartRepository;
        this.attendanceRepository = attendanceRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PosTransactionDto processCheckout(PosCheckoutRequest req) {
        String method = req.paymentMethod().trim().toUpperCase();
        if (!VALID_PAYMENT_METHODS.contains(method)) {
            throw new BusinessException("Metode pembayaran harus CASH, QRIS, DEBIT, atau TEMPO.");
        }

        int cashierId = SecurityUtils.currentUserId();
        String invoiceNo = posRepository.generateNextInvoiceNumber();

        record PendingTxItem(
                String itemType, Integer serviceId, Integer partId, String itemName,
                int qty, BigDecimal unitCost, BigDecimal unitSell,
                BigDecimal subtotal, BigDecimal commission, BigDecimal grossProfit
        ) {}

        List<PendingTxItem> txItems = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal laborSub = BigDecimal.ZERO;
        BigDecimal partsSub = BigDecimal.ZERO;
        BigDecimal discount = req.discountAmount() != null ? req.discountAmount().max(BigDecimal.ZERO) : BigDecimal.ZERO;
        BigDecimal commTotal = BigDecimal.ZERO;

        String cleanPlate = (req.plateNumber() != null && !req.plateNumber().isBlank())
                ? req.plateNumber().trim().toUpperCase() : "UMUM";
        String custName = (req.customerName() != null && !req.customerName().isBlank())
                ? req.customerName().trim() : cleanPlate;
        String custPhone = req.customerPhone() != null ? req.customerPhone().trim() : "";

        Integer resolvedSpkId = req.spkId();
        String txType;
        ServiceOrderDto existingSpk = null;
        boolean createAutoSpk = false;
        MechanicDto selectedMechanic = null;

        if (req.spkId() != null && req.spkId() > 0) {
            // Legacy settlement path for existing SELESAI SPK
            txType = "SPK_SETTLEMENT";
            existingSpk = spkRepository.findSpkWithItems(req.spkId(), true)
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Data SPK tidak ditemukan."));

            if (!"SELESAI".equals(existingSpk.status())) {
                throw new BusinessException("SPK " + existingSpk.spkNumber()
                        + " berstatus " + existingSpk.status() + " (harus SELESAI sebelum dibayar).");
            }

            if (req.customerName() == null || req.customerName().isBlank()) custName = existingSpk.customerName();
            if (custPhone.isBlank()) custPhone = existingSpk.customerPhone();
            subtotal = existingSpk.laborSubtotal().add(existingSpk.partsSubtotal());
            if (req.discountAmount() == null || req.discountAmount().compareTo(BigDecimal.ZERO) == 0) {
                discount = existingSpk.discountAmount();
            }
            discount = discount.min(subtotal);
            commTotal = existingSpk.mechanicCommissionTotal();

            for (ServiceOrderItemDto si : existingSpk.items()) {
                BigDecimal gp = si.subtotal()
                        .subtract(si.unitCostPrice().multiply(BigDecimal.valueOf(si.qty())))
                        .subtract(si.commissionAmount());
                txItems.add(new PendingTxItem(
                        si.itemType(), si.serviceId(), si.partId(), si.itemName(),
                        si.qty(), si.unitCostPrice(), si.unitSellingPrice(),
                        si.subtotal(), si.commissionAmount(), gp
                ));
            }
        } else if (req.items() != null && !req.items().isEmpty()) {
            // Unified Kasir & Servis flow ([JASA] + [PART])
            boolean hasService = req.items().stream().anyMatch(i -> "SERVICE".equalsIgnoreCase(i.itemType()));
            if (hasService) {
                if (req.mechanicId() == null || req.mechanicId() <= 0) {
                    throw new BusinessException("Pilih mekanik yang HADIR hari ini untuk transaksi jasa servis.");
                }
                selectedMechanic = attendanceRepository.findMechanicById(req.mechanicId())
                        .orElseThrow(() -> new BusinessException("Mekanik tidak ditemukan."));
                if (!selectedMechanic.active() || !attendanceRepository.isMechanicPresentOnDate(req.mechanicId(), LocalDate.now())) {
                    throw new BusinessException("Mekanik '" + selectedMechanic.fullName() + "' belum berstatus HADIR hari ini.");
                }
                createAutoSpk = true;
                txType = "SPK_SETTLEMENT";
            } else {
                txType = "DIRECT_PART_SALE";
            }

            for (UnifiedPosItemRequest item : req.items()) {
                String type = item.itemType().trim().toUpperCase();
                int qty = Math.max(1, item.qty());

                if ("SERVICE".equals(type)) {
                    String svcName;
                    BigDecimal unitSell;
                    BigDecimal perUnitComm;
                    final Integer reqSvcId = item.serviceId();
                    Integer svcId = reqSvcId;

                    if (reqSvcId != null && reqSvcId > 0) {
                        final BigDecimal defaultPct = selectedMechanic.defaultCommissionPct();
                        ServiceCatalogDto svc = spkRepository.findServiceById(reqSvcId)
                                .orElseThrow(() -> new BusinessException("Jasa servis ID " + reqSvcId + " tidak ditemukan."));
                        svcName = svc.serviceName();
                        unitSell = (item.unitSellingPrice() != null && item.unitSellingPrice().compareTo(BigDecimal.ZERO) > 0)
                                ? item.unitSellingPrice() : svc.standardFee();
                        BigDecimal pct = svc.mechanicCommissionPct().compareTo(BigDecimal.ZERO) > 0
                                ? svc.mechanicCommissionPct() : defaultPct;
                        perUnitComm = svc.commissionAmount().compareTo(BigDecimal.ZERO) > 0
                                ? svc.commissionAmount()
                                : unitSell.multiply(pct).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                    } else {
                        if (item.customName() == null || item.customName().isBlank()) {
                            throw new BusinessException("Nama jasa servis wajib diisi.");
                        }
                        if (item.unitSellingPrice() == null || item.unitSellingPrice().compareTo(BigDecimal.ZERO) <= 0) {
                            throw new BusinessException("Tarif jasa servis '" + item.customName() + "' harus lebih dari Rp 0.");
                        }
                        svcId = null;
                        svcName = item.customName().trim();
                        unitSell = item.unitSellingPrice();
                        perUnitComm = unitSell.multiply(selectedMechanic.defaultCommissionPct())
                                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                    }

                    BigDecimal lineSub = unitSell.multiply(BigDecimal.valueOf(qty));
                    BigDecimal lineComm = perUnitComm.multiply(BigDecimal.valueOf(qty));
                    BigDecimal gp = lineSub.subtract(lineComm);

                    laborSub = laborSub.add(lineSub);
                    commTotal = commTotal.add(lineComm);
                    subtotal = subtotal.add(lineSub);

                    txItems.add(new PendingTxItem(
                            "SERVICE", svcId, null, svcName,
                            qty, BigDecimal.ZERO, unitSell,
                            lineSub, lineComm, gp
                    ));
                } else if ("PART".equals(type)) {
                    if (item.partId() == null) {
                        throw new BusinessException("ID sparepart wajib diisi.");
                    }
                    SparepartDto deducted = sparepartRepository.deductStockAtomic(
                            item.partId(),
                            qty,
                            "POS_DIRECT_SALE",
                            invoiceNo,
                            "Penjualan Kasir " + cleanPlate + " (" + invoiceNo + ")",
                            cashierId
                    );
                    BigDecimal unitSell = (item.unitSellingPrice() != null && item.unitSellingPrice().compareTo(BigDecimal.ZERO) > 0)
                            ? item.unitSellingPrice() : deducted.sellingPrice();
                    BigDecimal lineSub = unitSell.multiply(BigDecimal.valueOf(qty));
                    BigDecimal gp = lineSub.subtract(deducted.purchasePrice().multiply(BigDecimal.valueOf(qty)));

                    partsSub = partsSub.add(lineSub);
                    subtotal = subtotal.add(lineSub);

                    txItems.add(new PendingTxItem(
                            "PART", null, deducted.partId(), deducted.partName(),
                            qty, deducted.purchasePrice(), unitSell,
                            lineSub, BigDecimal.ZERO, gp
                    ));
                } else {
                    throw new BusinessException("Tipe item kasir harus SERVICE atau PART.");
                }
            }
        } else {
            // Backward compatible cartLines flow
            txType = "DIRECT_PART_SALE";
            if (req.cartLines() == null || req.cartLines().isEmpty()) {
                throw new BusinessException("Keranjang masih kosong. Tambahkan jasa servis atau sparepart.");
            }

            for (PosCartLineRequest line : req.cartLines()) {
                int qty = Math.max(1, line.qty());
                SparepartDto deducted = sparepartRepository.deductStockAtomic(
                        line.partId(),
                        qty,
                        "POS_DIRECT_SALE",
                        invoiceNo,
                        "Penjualan langsung kasir " + invoiceNo,
                        cashierId
                );

                BigDecimal sellPrice = (line.unitSellingPrice() != null && line.unitSellingPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? line.unitSellingPrice() : deducted.sellingPrice();
                BigDecimal lineSub = sellPrice.multiply(BigDecimal.valueOf(qty));
                BigDecimal gp = lineSub.subtract(deducted.purchasePrice().multiply(BigDecimal.valueOf(qty)));
                partsSub = partsSub.add(lineSub);
                subtotal = subtotal.add(lineSub);

                txItems.add(new PendingTxItem(
                        "PART", null, deducted.partId(), deducted.partName(),
                        qty, deducted.purchasePrice(), sellPrice,
                        lineSub, BigDecimal.ZERO, gp
                ));
            }
        }

        discount = discount.min(subtotal);
        BigDecimal grandTotal = subtotal.subtract(discount).max(BigDecimal.ZERO);

        if (createAutoSpk && selectedMechanic != null) {
            String autoSpkNumber = spkRepository.generateNextSpkNumber();
            int autoSpkId = spkRepository.insertSpkHeader(
                    autoSpkNumber,
                    cleanPlate,
                    custName,
                    custPhone,
                    "Servis Kasir",
                    0,
                    0,
                    req.notes() != null ? req.notes().trim() : "Transaksi Kasir & Servis",
                    selectedMechanic.mechanicId(),
                    "LUNAS",
                    laborSub,
                    partsSub,
                    discount,
                    grandTotal,
                    commTotal,
                    true,
                    cashierId
            );
            spkRepository.updateSpkStatus(autoSpkId, "LUNAS", true);
            for (PendingTxItem item : txItems) {
                spkRepository.insertSpkItem(
                        autoSpkId, item.itemType(), item.serviceId(), item.partId(),
                        item.itemName(), item.qty(), item.unitCost(), item.unitSell(),
                        item.subtotal(), item.commission()
                );
            }
            resolvedSpkId = autoSpkId;
        }

        BigDecimal cashReceived = BigDecimal.ZERO;
        BigDecimal changeAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = grandTotal;
        BigDecimal remainingBalance = BigDecimal.ZERO;
        String paymentStatus = "LUNAS";
        LocalDate dueDate = null;

        switch (method) {
            case "CASH" -> {
                BigDecimal rec = req.cashReceived() != null ? req.cashReceived() : BigDecimal.ZERO;
                if (rec.compareTo(grandTotal) < 0) {
                    throw new BusinessException("Uang tunai kurang. Total tagihan Rp " + grandTotal.toPlainString());
                }
                cashReceived = rec;
                changeAmount = rec.subtract(grandTotal);
            }
            case "QRIS", "DEBIT" -> {
                cashReceived = grandTotal;
                changeAmount = BigDecimal.ZERO;
            }
            case "TEMPO" -> {
                BigDecimal dp = req.initialDpAmount() != null
                        ? req.initialDpAmount().max(BigDecimal.ZERO).min(grandTotal)
                        : BigDecimal.ZERO;
                paidAmount = dp;
                remainingBalance = grandTotal.subtract(dp);
                paymentStatus = remainingBalance.compareTo(BigDecimal.ZERO) <= 0 ? "LUNAS" : "BELUM_LUNAS";
                dueDate = req.dueDate() != null ? req.dueDate() : LocalDate.now().plusDays(7);
            }
        }

        int txId = posRepository.insertTransactionHeader(
                invoiceNo, resolvedSpkId, txType, cashierId,
                custName, custPhone, subtotal, discount, grandTotal,
                method, cashReceived, changeAmount, dueDate, paidAmount, remainingBalance,
                paymentStatus, commTotal, req.notes()
        );

        for (PendingTxItem item : txItems) {
            posRepository.insertTransactionItem(
                    txId, item.itemType(), item.serviceId(), item.partId(), item.itemName(),
                    item.qty(), item.unitCost(), item.unitSell(), item.subtotal(),
                    item.commission(), item.grossProfit()
            );
        }

        if ("TEMPO".equals(method) && paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            posRepository.insertReceivablePayment(txId, paidAmount, "CASH", cashierId, "DP Awal Pembayaran Tempo");
        }

        if (existingSpk != null) {
            spkRepository.updateSpkStatus(existingSpk.spkId(), "LUNAS", null);
        }

        userRepository.insertAuditTrail(
                "tr_pos_transactions",
                invoiceNo,
                txType,
                "",
                "Plat=" + cleanPlate + "; Total=" + grandTotal + "; Metode=" + method + "; Komisi=" + commTotal,
                cashierId,
                "API-CLIENT"
        );

        return posRepository.findTransactionWithItems(txId, false).orElseThrow();
    }

    public List<PosTransactionDto> getTransactions(LocalDate fromDate, LocalDate toDate,
                                                   String search, boolean onlyReceivables, int limit) {
        return posRepository.findTransactions(fromDate, toDate, search, onlyReceivables, Math.clamp(limit, 1, 300));
    }

    public PosTransactionDto getTransactionDetail(int transactionId) {
        return posRepository.findTransactionWithItems(transactionId, false)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Transaksi tidak ditemukan."));
    }

    public List<ReceivablePaymentDto> getReceivablePayments(int transactionId) {
        return posRepository.findReceivablePayments(transactionId);
    }

    @Transactional
    public PosTransactionDto receiveReceivablePayment(int transactionId, ReceivablePaymentRequest req) {
        String cleanMethod = req.paymentMethod().trim().toUpperCase();
        if (!VALID_INSTALLMENT_METHODS.contains(cleanMethod)) {
            throw new BusinessException("Metode pembayaran cicilan harus CASH, QRIS, atau DEBIT.");
        }

        PosTransactionDto tx = posRepository.findTransactionWithItems(transactionId, true)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Transaksi piutang tidak ditemukan."));

        if ("LUNAS".equals(tx.paymentStatus()) || tx.remainingBalance().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Transaksi " + tx.invoiceNumber() + " sudah lunas.");
        }

        if (req.amountPaid().compareTo(tx.remainingBalance()) > 0) {
            throw new BusinessException("Nominal melebihi sisa tagihan Rp " + tx.remainingBalance().toPlainString());
        }

        int userId = SecurityUtils.currentUserId();
        posRepository.insertReceivablePayment(transactionId, req.amountPaid(), cleanMethod, userId, req.notes());

        BigDecimal newPaid = tx.paidAmount().add(req.amountPaid());
        BigDecimal newRem = tx.remainingBalance().subtract(req.amountPaid()).max(BigDecimal.ZERO);
        String newStatus = newRem.compareTo(BigDecimal.ZERO) <= 0 ? "LUNAS" : "BELUM_LUNAS";

        posRepository.updateTransactionReceivableBalance(transactionId, newPaid, newRem, newStatus);

        userRepository.insertAuditTrail(
                "tr_receivable_payments",
                tx.invoiceNumber(),
                "RECEIVABLE_PAYMENT",
                "Sisa=" + tx.remainingBalance(),
                "Bayar=" + req.amountPaid() + "; SisaBaru=" + newRem + "; Status=" + newStatus,
                userId,
                "API-CLIENT"
        );

        return posRepository.findTransactionWithItems(transactionId, false).orElseThrow();
    }

    public ShiftPreviewDto previewShift(LocalDateTime shiftStart, BigDecimal openingCash) {
        int cashierId = SecurityUtils.currentUserId();
        LocalDateTime effectiveStart = shiftStart != null ? shiftStart : LocalDate.now().atStartOfDay();
        BigDecimal effectiveOpen = openingCash != null ? openingCash : BigDecimal.ZERO;
        return posRepository.computeShiftPreview(cashierId, effectiveStart, effectiveOpen);
    }

    @Transactional
    public CashierShiftDto closeShift(CloseShiftRequest req) {
        int cashierId = SecurityUtils.currentUserId();
        ShiftPreviewDto preview = posRepository.computeShiftPreview(cashierId, req.shiftStart(), req.openingCash());
        BigDecimal variance = req.actualCash().subtract(preview.expectedCash());
        String shiftCode = "SHF-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));

        int shiftId = posRepository.insertCashierShift(
                shiftCode, cashierId, req.shiftStart(), req.openingCash(),
                preview.expectedCash(), req.actualCash(), variance,
                preview.qrisTotal(), preview.debitTotal(), preview.tempoReceivablesCreated(),
                preview.transactionCount(), req.notes()
        );

        userRepository.insertAuditTrail(
                "tr_cashier_shifts",
                shiftCode,
                "SHIFT_CLOSED",
                "",
                "Expected=" + preview.expectedCash() + "; Actual=" + req.actualCash() + "; Selisih=" + variance,
                cashierId,
                "API-CLIENT"
        );

        return posRepository.findRecentShifts(20).stream()
                .filter(s -> s.shiftId() == shiftId)
                .findFirst()
                .orElseThrow();
    }

    public List<CashierShiftDto> getRecentShifts() {
        return posRepository.findRecentShifts(30);
    }
}
