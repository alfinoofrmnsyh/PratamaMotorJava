package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.*;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Menu Barang Masuk (Restock) dengan HPP Baru Editable dan Tab Audit Riwayat Perubahan HPP.
 */
public class InboundView {

    public record InboundDraftLine(int partId, String partCode, String partName, int qty, BigDecimal oldHpp, BigDecimal newHpp) {
        public BigDecimal subtotal() {
            return newHpp.multiply(BigDecimal.valueOf(qty));
        }

        public BigDecimal selisih() {
            return newHpp.subtract(oldHpp);
        }
    }

    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final ApiClient apiClient;
    private final TabPane rootTabs = new TabPane();

    // Tab 1: Penerimaan Barang Masuk
    private final TextField txtInvoiceNo = new TextField();
    private final DatePicker dpInboundDate = new DatePicker(LocalDate.now());
    private final TextField txtSupplierName = new TextField();
    private final TextField txtNotes = new TextField();

    private final ComboBox<SparepartDto> cmbPart = new ComboBox<>();
    private final TextField txtQty = new TextField("10");
    private final Label lblOldHpp = new Label("HPP Lama: Rp 0");
    private final TextField txtNewHpp = new TextField("0");
    private final ObservableList<InboundDraftLine> draftLines = FXCollections.observableArrayList();
    private final TableView<InboundDraftLine> tblDraft = new TableView<>(draftLines);
    private final TableView<StockInboundDto> tblInboundHistory = new TableView<>();

    // Tab 2: Riwayat Perubahan HPP
    private final CheckBox chkOnlyUnack = new CheckBox("Hanya yang Belum Dicek Owner");
    private final TableView<HppPriceHistoryDto> tblHppHistory = new TableView<>();

    public InboundView(ApiClient apiClient) {
        this.apiClient = apiClient;
        buildTabs();
        loadData();
    }

    public Parent getRoot() {
        return rootTabs;
    }

    private void buildTabs() {
        rootTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab t1 = new Tab("Input Barang Masuk & Update HPP", UiHelpers.wrapScroll(buildInboundTab()));
        t1.setGraphic(LucideIcons.packageBox(15, Color.web("#1B365D")));

        Tab t2 = new Tab("Riwayat Perubahan HPP", UiHelpers.wrapScroll(buildHppHistoryTab()));
        t2.setGraphic(LucideIcons.trendingUp(15, Color.web("#1B365D")));

        rootTabs.getTabs().addAll(t1, t2);
    }

    private VBox buildInboundTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        VBox formCard = new VBox(12);
        formCard.getStyleClass().add("bento-card");
        Label title = new Label("Penerimaan Stok Sparepart dari Supplier (HPP Baru Editable)");
        title.getStyleClass().add("section-heading");

        HBox headerRow = new HBox(12);
        headerRow.setAlignment(Pos.CENTER_LEFT);
        txtInvoiceNo.setPromptText("No. Faktur / Nota Supplier (mis: FKT-001)");
        txtInvoiceNo.setPrefWidth(220);
        dpInboundDate.setPrefWidth(145);
        txtSupplierName.setPromptText("Nama Supplier (mis: PT Astra Otoparts)");
        HBox.setHgrow(txtSupplierName, Priority.ALWAYS);
        txtNotes.setPromptText("Catatan faktur (opsional)");
        txtNotes.setPrefWidth(210);
        headerRow.getChildren().addAll(
                new VBox(4, new Label("No. Faktur *"), txtInvoiceNo),
                new VBox(4, new Label("Tanggal *"), dpInboundDate),
                new VBox(4, new Label("Supplier *"), txtSupplierName),
                new VBox(4, new Label("Catatan"), txtNotes)
        );

        HBox itemRow = new HBox(12);
        itemRow.setAlignment(Pos.BOTTOM_LEFT);

        cmbPart.setPromptText("Pilih Sparepart...");
        cmbPart.setPrefWidth(300);
        cmbPart.setOnAction(e -> {
            SparepartDto p = cmbPart.getValue();
            if (p != null) {
                lblOldHpp.setText("HPP Lama: " + UiHelpers.formatRupiah(p.purchasePrice()));
                txtNewHpp.setText(p.purchasePrice().toPlainString());
            }
        });

        txtQty.setPrefWidth(75);
        txtNewHpp.setPrefWidth(145);
        lblOldHpp.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #005A9C;");

        Button btnAddLine = new Button("Tambah Item", LucideIcons.plus(15, Color.web("#1B365D")));
        btnAddLine.getStyleClass().add("btn-outline");
        btnAddLine.setOnAction(e -> addDraftLine());

        Button btnSubmit = new Button("Simpan Barang Masuk", LucideIcons.checkCircle(15, Color.WHITE));
        btnSubmit.getStyleClass().add("btn-primary");
        btnSubmit.setOnAction(e -> submitInbound());

        itemRow.getChildren().addAll(
                new VBox(4, new Label("Sparepart"), cmbPart),
                new VBox(4, new Label("Qty Masuk"), txtQty),
                new VBox(4, lblOldHpp, txtNewHpp),
                btnAddLine,
                btnSubmit
        );

        configureDraftTable();
        formCard.getChildren().addAll(title, headerRow, itemRow, tblDraft);

        VBox histCard = new VBox(12);
        histCard.getStyleClass().add("bento-card");
        Label hTitle = new Label("Riwayat Penerimaan Barang Masuk (tr_stock_inbound)");
        hTitle.getStyleClass().add("section-heading");
        configureInboundHistoryTable();
        histCard.getChildren().addAll(hTitle, tblInboundHistory);

        page.getChildren().addAll(formCard, histCard);
        return page;
    }

    private void configureDraftTable() {
        UiHelpers.styleDataTable(tblDraft);
        tblDraft.setPrefHeight(200);
        tblDraft.setPlaceholder(new Label("Tambahkan item sparepart dan sesuaikan HPP Baru jika harga beli supplier berubah."));

        TableColumn<InboundDraftLine, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(95);

        TableColumn<InboundDraftLine, String> cName = new TableColumn<>("NAMA SPAREPART");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partName()));
        cName.setPrefWidth(220);

        TableColumn<InboundDraftLine, String> cQty = new TableColumn<>("QTY");
        cQty.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().qty())));
        cQty.setPrefWidth(65);

        TableColumn<InboundDraftLine, String> cOld = new TableColumn<>("HPP LAMA");
        cOld.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().oldHpp())));
        cOld.setCellFactory(UiHelpers.currencyCell());
        cOld.setPrefWidth(115);

        TableColumn<InboundDraftLine, String> cNew = new TableColumn<>("HPP BARU");
        cNew.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().newHpp())));
        cNew.setCellFactory(UiHelpers.currencyCell());
        cNew.setPrefWidth(115);

        TableColumn<InboundDraftLine, String> cDiff = new TableColumn<>("SELISIH HPP");
        cDiff.setCellValueFactory(d -> {
            BigDecimal s = d.getValue().selisih();
            if (s.compareTo(BigDecimal.ZERO) == 0) return new SimpleStringProperty("Tetap");
            return new SimpleStringProperty((s.compareTo(BigDecimal.ZERO) > 0 ? "+" : "") + UiHelpers.formatRupiah(s));
        });
        cDiff.setPrefWidth(115);

        TableColumn<InboundDraftLine, String> cSub = new TableColumn<>("SUBTOTAL");
        cSub.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().subtotal())));
        cSub.setCellFactory(UiHelpers.currencyCell());
        cSub.setPrefWidth(125);

        TableColumn<InboundDraftLine, Void> cDel = new TableColumn<>("AKSI");
        cDel.setPrefWidth(56);
        cDel.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("", LucideIcons.trash2(15, Color.web("#1B365D")));
            {
                btn.getStyleClass().addAll("btn-ghost-icon", "btn-ghost-navy");
                btn.setTooltip(new Tooltip("Hapus baris"));
                btn.setOnAction(e -> draftLines.remove(getIndex()));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setAlignment(Pos.CENTER);
            }
        });

        tblDraft.getColumns().setAll(cCode, cName, cQty, cOld, cNew, cDiff, cSub, cDel);
    }

    private void configureInboundHistoryTable() {
        UiHelpers.styleDataTable(tblInboundHistory);
        tblInboundHistory.setPrefHeight(270);

        TableColumn<StockInboundDto, String> cInv = new TableColumn<>("NO. FAKTUR");
        cInv.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().invoiceNumber()));
        cInv.setCellFactory(UiHelpers.codeCell());
        cInv.setPrefWidth(120);

        TableColumn<StockInboundDto, String> cDt = new TableColumn<>("TANGGAL");
        cDt.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().inboundDate().toString()));
        cDt.setPrefWidth(95);

        TableColumn<StockInboundDto, String> cSup = new TableColumn<>("SUPPLIER");
        cSup.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().supplierName()));
        cSup.setPrefWidth(160);

        TableColumn<StockInboundDto, String> cPart = new TableColumn<>("SPAREPART");
        cPart.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partCode() + " - " + d.getValue().partName()));
        cPart.setPrefWidth(210);

        TableColumn<StockInboundDto, String> cQty = new TableColumn<>("QTY");
        cQty.setCellValueFactory(d -> new SimpleStringProperty("+" + d.getValue().qtyReceived()));
        cQty.setPrefWidth(65);

        TableColumn<StockInboundDto, String> cHpp = new TableColumn<>("HPP LAMA -> BARU");
        cHpp.setCellValueFactory(d -> new SimpleStringProperty(
                UiHelpers.formatRupiah(d.getValue().oldHpp()) + " -> " + UiHelpers.formatRupiah(d.getValue().newHpp())));
        cHpp.setPrefWidth(185);

        TableColumn<StockInboundDto, String> cSub = new TableColumn<>("SUBTOTAL");
        cSub.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().subtotal())));
        cSub.setCellFactory(UiHelpers.currencyCell());
        cSub.setPrefWidth(120);

        tblInboundHistory.getColumns().setAll(cInv, cDt, cSup, cPart, cQty, cHpp, cSub);
    }

    private VBox buildHppHistoryTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        Label info = new Label("Audit Log Perubahan Harga Beli (HPP) Sparepart");
        info.getStyleClass().add("section-heading");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        chkOnlyUnack.setOnAction(e -> refreshHppHistory());
        Button btnRefresh = new Button("Muat Ulang", LucideIcons.refreshCw(15, Color.web("#1B365D")));
        btnRefresh.getStyleClass().add("btn-outline");
        btnRefresh.setOnAction(e -> refreshHppHistory());
        bar.getChildren().addAll(info, sp, chkOnlyUnack, btnRefresh);

        VBox card = new VBox(12);
        card.getStyleClass().add("bento-card");
        UiHelpers.styleDataTable(tblHppHistory);
        tblHppHistory.setPrefHeight(540);
        tblHppHistory.setPlaceholder(new Label("Belum ada catatan perubahan HPP sparepart."));

        TableColumn<HppPriceHistoryDto, String> cDt = new TableColumn<>("WAKTU");
        cDt.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().changedAt().format(DT_FMT)));
        cDt.setPrefWidth(125);

        TableColumn<HppPriceHistoryDto, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(90);

        TableColumn<HppPriceHistoryDto, String> cName = new TableColumn<>("NAMA SPAREPART");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partName()));
        cName.setPrefWidth(185);

        TableColumn<HppPriceHistoryDto, String> cOld = new TableColumn<>("HPP LAMA");
        cOld.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().oldHpp())));
        cOld.setCellFactory(UiHelpers.currencyCell());
        cOld.setPrefWidth(110);

        TableColumn<HppPriceHistoryDto, String> cNew = new TableColumn<>("HPP BARU");
        cNew.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().newHpp())));
        cNew.setCellFactory(UiHelpers.currencyCell());
        cNew.setPrefWidth(110);

        TableColumn<HppPriceHistoryDto, String> cDiff = new TableColumn<>("SELISIH");
        cDiff.setCellValueFactory(d -> {
            var h = d.getValue();
            String sign = h.selisihHpp().compareTo(BigDecimal.ZERO) > 0 ? "+" : "";
            return new SimpleStringProperty(sign + UiHelpers.formatRupiah(h.selisihHpp()) + " (" + sign + h.selisihPersen() + "%)");
        });
        cDiff.setPrefWidth(140);

        TableColumn<HppPriceHistoryDto, String> cSup = new TableColumn<>("CATATAN SUPPLIER");
        cSup.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().supplierNote()));
        cSup.setPrefWidth(180);

        TableColumn<HppPriceHistoryDto, String> cBy = new TableColumn<>("DIUBAH OLEH");
        cBy.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().changedBy()));
        cBy.setPrefWidth(120);

        TableColumn<HppPriceHistoryDto, String> cStat = new TableColumn<>("STATUS OWNER");
        cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().acknowledgedByOwner() ? "SUDAH DICEK" : "MENUNGGU"));
        cStat.setCellFactory(UiHelpers.statusBadgeCell());
        cStat.setPrefWidth(110);

        tblHppHistory.getColumns().setAll(cDt, cCode, cName, cOld, cNew, cDiff, cSup, cBy, cStat);

        if (SessionState.isAdmin()) {
            TableColumn<HppPriceHistoryDto, Void> cAck = new TableColumn<>("AKSI");
            cAck.setPrefWidth(135);
            cAck.setCellFactory(col -> new TableCell<>() {
                private final Button btn = new Button("Tandai Dicek", LucideIcons.check(13, Color.WHITE));
                {
                    btn.getStyleClass().add("btn-primary");
                    btn.setStyle("-fx-min-height: 28; -fx-pref-height: 28; -fx-font-size: 11px; -fx-padding: 0 10 0 10;");
                    btn.setOnAction(e -> acknowledge(getTableView().getItems().get(getIndex())));
                }
                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty) {
                        setGraphic(null);
                    } else {
                        HppPriceHistoryDto row = getTableView().getItems().get(getIndex());
                        setGraphic(row.acknowledgedByOwner() ? null : btn);
                        setAlignment(Pos.CENTER);
                    }
                }
            });
            tblHppHistory.getColumns().add(cAck);
        }

        card.getChildren().add(tblHppHistory);
        page.getChildren().addAll(bar, card);
        return page;
    }

    private void addDraftLine() {
        SparepartDto p = cmbPart.getValue();
        if (p == null) {
            UiHelpers.showError("Pilih Sparepart", "Pilih sparepart terlebih dahulu.");
            return;
        }
        int qty = Math.max(1, parseIntSafe(txtQty.getText(), 1));
        BigDecimal newHpp = parseDecimalSafe(txtNewHpp.getText());
        if (newHpp.compareTo(BigDecimal.ZERO) < 0) {
            UiHelpers.showError("HPP Tidak Valid", "Nominal HPP Baru tidak boleh negatif.");
            return;
        }
        draftLines.add(new InboundDraftLine(p.partId(), p.sku(), p.partName(), qty, p.purchasePrice(), newHpp));
    }

    private void submitInbound() {
        if (txtInvoiceNo.getText().trim().isEmpty() || txtSupplierName.getText().trim().isEmpty()) {
            UiHelpers.showError("Validasi Faktur", "No. Faktur/Nota dan Nama Supplier wajib diisi.");
            return;
        }
        if (draftLines.isEmpty()) {
            UiHelpers.showError("Daftar Item Kosong", "Tambahkan minimal 1 item sparepart pada daftar barang masuk.");
            return;
        }
        List<StockInboundItemRequest> items = draftLines.stream()
                .map(d -> new StockInboundItemRequest(d.partId(), d.qty(), d.newHpp()))
                .toList();
        StockInboundRequest req = new StockInboundRequest(
                txtInvoiceNo.getText().trim(),
                txtSupplierName.getText().trim(),
                dpInboundDate.getValue() != null ? dpInboundDate.getValue() : LocalDate.now(),
                txtNotes.getText().trim(),
                items
        );
        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/inbound", req, Object.class),
                res -> {
                    UiHelpers.showInfo("Barang Masuk Disimpan",
                            "Stok berhasil ditambahkan secara atomik dan perubahan HPP telah dicatat.");
                    draftLines.clear();
                    txtInvoiceNo.clear();
                    txtSupplierName.clear();
                    txtNotes.clear();
                    loadData();
                },
                err -> UiHelpers.showError("Gagal Simpan Barang Masuk", err.getMessage())
        );
    }

    private void acknowledge(HppPriceHistoryDto row) {
        UiHelpers.runAsync(
                () -> apiClient.patch("/api/v1/hpp-history/" + row.historyId() + "/acknowledge", null, Object.class),
                res -> refreshHppHistory(),
                err -> UiHelpers.showError("Gagal Verifikasi HPP", err.getMessage())
        );
    }

    private void loadData() {
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/spareparts?activeOnly=true", SparepartDto.class),
                list -> cmbPart.setItems(FXCollections.observableArrayList(list)),
                null
        );
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/inbound", StockInboundDto.class),
                list -> tblInboundHistory.setItems(FXCollections.observableArrayList(list)),
                null
        );
        refreshHppHistory();
    }

    private void refreshHppHistory() {
        boolean unack = chkOnlyUnack.isSelected();
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/hpp-history?unacknowledgedOnly=" + unack, HppPriceHistoryDto.class),
                list -> tblHppHistory.setItems(FXCollections.observableArrayList(list)),
                null
        );
    }

    private static int parseIntSafe(String raw, int fallback) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static BigDecimal parseDecimalSafe(String raw) {
        try {
            return new BigDecimal(raw.trim().replace(",", ""));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}
