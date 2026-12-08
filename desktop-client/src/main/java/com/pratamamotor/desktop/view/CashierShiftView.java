package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.CashierShiftDto;
import com.pratamamotor.desktop.model.ApiModels.CloseShiftRequest;
import com.pratamamotor.desktop.model.ApiModels.ShiftPreviewDto;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.math.BigDecimal;

/**
 * Menu terpisah untuk Tutup Shift Kasir dan Audit Selisih Laci Kas.
 */
public class CashierShiftView {

    private final ApiClient apiClient;
    private final VBox container = new VBox(16);
    private final ScrollPane scrollRoot;

    private final TextField txtOpeningCash = new TextField("500000");
    private final TextField txtActualCash = new TextField("0");
    private final Label lblShiftPreview = new Label("Klik 'Hitung Pratinjau Shift' untuk melihat ringkasan laci kasir.");
    private final TableView<CashierShiftDto> tblShifts = new TableView<>();

    public CashierShiftView(ApiClient apiClient) {
        this.apiClient = apiClient;
        buildUi();
        this.scrollRoot = UiHelpers.wrapScroll(container);
        refreshShifts();
    }

    public Parent getRoot() {
        return scrollRoot;
    }

    private void buildUi() {
        container.setPadding(new Insets(2, 4, 24, 2));

        HBox top = new HBox(12);
        top.getStyleClass().add("bento-card");
        top.setAlignment(Pos.CENTER_LEFT);

        Button btnPreview = new Button("Hitung Pratinjau Shift", LucideIcons.refreshCw(15, Color.WHITE));
        btnPreview.getStyleClass().add("btn-primary");
        btnPreview.setOnAction(e -> previewShift());

        Button btnCloseShift = new Button("Tutup Shift & Simpan", LucideIcons.checkCircle(15, Color.web("#1B365D")));
        btnCloseShift.getStyleClass().add("btn-cyan");
        btnCloseShift.setOnAction(e -> closeShift());

        top.getChildren().addAll(
                new Label("Modal Awal Laci:"), txtOpeningCash,
                btnPreview,
                new Label("Uang Fisik Aktual:"), txtActualCash,
                btnCloseShift
        );

        VBox previewCard = new VBox(8);
        previewCard.getStyleClass().add("bento-card-soft-blue");
        lblShiftPreview.setStyle("-fx-font-size: 13px; -fx-font-weight: 600; -fx-text-fill: #1B365D;");
        previewCard.getChildren().add(lblShiftPreview);

        VBox histCard = new VBox(12);
        histCard.getStyleClass().add("bento-card");
        Label hTitle = new Label("Riwayat Penutupan Shift Kasir");
        hTitle.getStyleClass().add("section-heading");
        UiHelpers.styleDataTable(tblShifts);
        tblShifts.setPrefHeight(480);

        TableColumn<CashierShiftDto, String> cCode = new TableColumn<>("KODE SHIFT");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().shiftCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(160);

        TableColumn<CashierShiftDto, String> cCashier = new TableColumn<>("KASIR");
        cCashier.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().cashierName()));
        cCashier.setPrefWidth(170);

        TableColumn<CashierShiftDto, String> cExp = new TableColumn<>("KAS SISTEM");
        cExp.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().expectedCash())));
        cExp.setCellFactory(UiHelpers.currencyCell());
        cExp.setPrefWidth(135);

        TableColumn<CashierShiftDto, String> cAct = new TableColumn<>("KAS AKTUAL");
        cAct.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().actualCash())));
        cAct.setCellFactory(UiHelpers.currencyCell());
        cAct.setPrefWidth(135);

        TableColumn<CashierShiftDto, String> cVar = new TableColumn<>("SELISIH");
        cVar.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().varianceAmount())));
        cVar.setCellFactory(UiHelpers.currencyCell());
        cVar.setPrefWidth(125);

        TableColumn<CashierShiftDto, String> cQris = new TableColumn<>("QRIS");
        cQris.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().qrisTotal())));
        cQris.setCellFactory(UiHelpers.currencyCell());
        cQris.setPrefWidth(125);

        tblShifts.getColumns().setAll(cCode, cCashier, cExp, cAct, cVar, cQris);
        histCard.getChildren().addAll(hTitle, tblShifts);

        container.getChildren().addAll(top, previewCard, histCard);
    }

    private void previewShift() {
        BigDecimal open = parseDecimalSafe(txtOpeningCash.getText());
        SessionState.setOpeningCash(open);
        UiHelpers.runAsync(
                () -> apiClient.get("/api/v1/pos/shifts/preview?shiftStart=" + SessionState.getShiftStart()
                        + "&openingCash=" + open.toPlainString(), ShiftPreviewDto.class),
                p -> {
                    lblShiftPreview.setText(String.format(
                            "Transaksi: %d | Tunai Penjualan: %s | Tunai Piutang: %s | Kas Diharapkan: %s | QRIS: %s | DEBIT: %s | TEMPO Baru: %s",
                            p.transactionCount(),
                            UiHelpers.formatRupiah(p.cashSalesTotal()),
                            UiHelpers.formatRupiah(p.cashTempoPaymentsTotal()),
                            UiHelpers.formatRupiah(p.expectedCash()),
                            UiHelpers.formatRupiah(p.qrisTotal()),
                            UiHelpers.formatRupiah(p.debitTotal()),
                            UiHelpers.formatRupiah(p.tempoReceivablesCreated())
                    ));
                    txtActualCash.setText(p.expectedCash().toPlainString());
                },
                err -> UiHelpers.showError("Gagal Hitung Shift", err.getMessage())
        );
    }

    private void closeShift() {
        BigDecimal open = parseDecimalSafe(txtOpeningCash.getText());
        BigDecimal actual = parseDecimalSafe(txtActualCash.getText());
        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/pos/shifts/close",
                        new CloseShiftRequest(SessionState.getShiftStart(), open, actual, "Tutup shift dari POS Desktop"),
                        CashierShiftDto.class),
                closed -> {
                    UiHelpers.showInfo("Shift Ditutup",
                            "Shift " + closed.shiftCode() + " disimpan. Selisih kas: " + UiHelpers.formatRupiah(closed.varianceAmount()));
                    refreshShifts();
                },
                err -> UiHelpers.showError("Gagal Tutup Shift", err.getMessage())
        );
    }

    private void refreshShifts() {
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/pos/shifts", CashierShiftDto.class),
                list -> tblShifts.setItems(FXCollections.observableArrayList(list)),
                null
        );
    }

    private static BigDecimal parseDecimalSafe(String raw) {
        try {
            return new BigDecimal(raw.trim().replace(",", ""));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}
