package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.model.ApiModels.PosTransactionDto;
import com.pratamamotor.desktop.model.ApiModels.ReceivablePaymentRequest;
import com.pratamamotor.desktop.service.ApiClient;
import com.pratamamotor.desktop.service.ThermalReceiptService;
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
 * Menu terpisah untuk Riwayat Transaksi Kasir & Pelunasan Piutang TEMPO.
 */
public class ReceivablesHistoryView {

    private final ApiClient apiClient;
    private final ThermalReceiptService receiptService;
    private final VBox container = new VBox(16);
    private final ScrollPane scrollRoot;

    private final CheckBox chkOnlyReceivables = new CheckBox("Hanya Piutang TEMPO (Belum Lunas)");
    private final TextField txtTxSearch = new TextField();
    private final TableView<PosTransactionDto> tblHistory = new TableView<>();

    public ReceivablesHistoryView(ApiClient apiClient) {
        this.apiClient = apiClient;
        this.receiptService = new ThermalReceiptService(apiClient.getConfig());
        buildUi();
        this.scrollRoot = UiHelpers.wrapScroll(container);
        refreshHistory();
    }

    public Parent getRoot() {
        return scrollRoot;
    }

    private void buildUi() {
        container.setPadding(new Insets(2, 4, 24, 2));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        txtTxSearch.setPromptText("Cari No. Nota, Pelanggan, Plat, atau SPK...");
        txtTxSearch.setPrefWidth(280);
        txtTxSearch.setOnAction(e -> refreshHistory());
        chkOnlyReceivables.setOnAction(e -> refreshHistory());

        Button btnFind = new Button("Cari Transaksi", LucideIcons.search(15, Color.WHITE));
        btnFind.getStyleClass().add("btn-primary");
        btnFind.setOnAction(e -> refreshHistory());

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button btnPayTempo = new Button("Terima Cicilan Tempo", LucideIcons.wallet(15, Color.web("#1B365D")));
        btnPayTempo.getStyleClass().add("btn-cyan");
        btnPayTempo.setOnAction(e -> receiveSelectedReceivable());

        Button btnReprint = new Button("Cetak Ulang Struk", LucideIcons.printer(15, Color.web("#1B365D")));
        btnReprint.getStyleClass().add("btn-outline");
        btnReprint.setOnAction(e -> reprintSelected());

        bar.getChildren().addAll(txtTxSearch, chkOnlyReceivables, btnFind, sp, btnPayTempo, btnReprint);

        VBox tableCard = new VBox(12);
        tableCard.getStyleClass().add("bento-card");
        Label title = new Label("Daftar Transaksi Kasir & Tagihan Piutang Pelanggan");
        title.getStyleClass().add("section-heading");

        UiHelpers.styleDataTable(tblHistory);
        tblHistory.setPrefHeight(560);

        TableColumn<PosTransactionDto, String> cInv = new TableColumn<>("NO. NOTA");
        cInv.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().invoiceNumber()));
        cInv.setCellFactory(UiHelpers.codeCell());
        cInv.setPrefWidth(145);

        TableColumn<PosTransactionDto, String> cCust = new TableColumn<>("PELANGGAN / SPK");
        cCust.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().customerName() + (d.getValue().plateNumber().isBlank() ? "" : " (" + d.getValue().plateNumber() + ")")));
        cCust.setPrefWidth(240);

        TableColumn<PosTransactionDto, String> cMeth = new TableColumn<>("METODE");
        cMeth.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentMethod()));
        cMeth.setPrefWidth(95);

        TableColumn<PosTransactionDto, String> cTot = new TableColumn<>("GRAND TOTAL");
        cTot.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().grandTotal())));
        cTot.setCellFactory(UiHelpers.currencyCell());
        cTot.setPrefWidth(140);

        TableColumn<PosTransactionDto, String> cRem = new TableColumn<>("SISA PIUTANG");
        cRem.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().remainingBalance())));
        cRem.setCellFactory(UiHelpers.currencyCell());
        cRem.setPrefWidth(140);

        TableColumn<PosTransactionDto, String> cStatus = new TableColumn<>("STATUS");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentStatus()));
        cStatus.setCellFactory(UiHelpers.statusBadgeCell());
        cStatus.setPrefWidth(125);

        tblHistory.getColumns().setAll(cInv, cCust, cMeth, cTot, cRem, cStatus);
        tableCard.getChildren().addAll(title, tblHistory);

        container.getChildren().addAll(bar, tableCard);
    }

    private void refreshHistory() {
        String q = ApiClient.encodeParam(txtTxSearch.getText().trim());
        boolean onlyRec = chkOnlyReceivables.isSelected();
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/pos/transactions?onlyReceivables=" + onlyRec + "&search=" + q, PosTransactionDto.class),
                list -> tblHistory.setItems(FXCollections.observableArrayList(list)),
                err -> UiHelpers.showError("Gagal Memuat Transaksi", err.getMessage())
        );
    }

    private void receiveSelectedReceivable() {
        PosTransactionDto sel = tblHistory.getSelectionModel().getSelectedItem();
        if (sel == null) {
            UiHelpers.showError("Pilih Transaksi", "Pilih transaksi piutang TEMPO terlebih dahulu.");
            return;
        }
        if ("LUNAS".equals(sel.paymentStatus())) {
            UiHelpers.showInfo("Sudah Lunas", "Transaksi " + sel.invoiceNumber() + " sudah lunas.");
            return;
        }

        TextInputDialog amtDlg = new TextInputDialog(sel.remainingBalance().toPlainString());
        amtDlg.setTitle("Pembayaran Piutang " + sel.invoiceNumber());
        amtDlg.setHeaderText("Sisa Tagihan: " + UiHelpers.formatRupiah(sel.remainingBalance()));
        amtDlg.setContentText("Nominal Bayar (Rp):");
        amtDlg.showAndWait().ifPresent(raw -> {
            BigDecimal amt = parseDecimalSafe(raw);
            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/pos/transactions/" + sel.transactionId() + "/receivables",
                            new ReceivablePaymentRequest(amt, "CASH", "Pelunasan/cicilan piutang kasir"),
                            PosTransactionDto.class),
                    updated -> {
                        UiHelpers.showInfo("Pembayaran Dicatat",
                                "Status baru: " + updated.paymentStatus() + " | Sisa: " + UiHelpers.formatRupiah(updated.remainingBalance()));
                        refreshHistory();
                    },
                    err -> UiHelpers.showError("Gagal Catat Pembayaran", err.getMessage())
            );
        });
    }

    private void reprintSelected() {
        PosTransactionDto sel = tblHistory.getSelectionModel().getSelectedItem();
        if (sel == null) return;
        UiHelpers.runAsync(
                () -> apiClient.get("/api/v1/pos/transactions/" + sel.transactionId(), PosTransactionDto.class),
                tx -> UiHelpers.showReceiptDialog(receiptService, tx),
                err -> UiHelpers.showError("Gagal Muat Struk", err.getMessage())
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
