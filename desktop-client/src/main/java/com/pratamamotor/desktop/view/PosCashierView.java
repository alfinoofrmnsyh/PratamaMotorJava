package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.model.ApiModels.*;
import com.pratamamotor.desktop.service.ApiClient;
import com.pratamamotor.desktop.service.ThermalReceiptService;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Pusat Kasir & Servis Terpadu:
 * Menggabungkan item [JASA] dan [PART] dalam satu transaksi atomik tanpa form SPK terpisah.
 */
public class PosCashierView {

    public record CartItem(
            String itemType, // SERVICE atau PART
            Integer serviceId,
            Integer partId,
            String name,
            int qty,
            BigDecimal unitPrice,
            BigDecimal commissionPerUnit
    ) {
        public BigDecimal subtotal() {
            return unitPrice.multiply(BigDecimal.valueOf(qty));
        }

        public BigDecimal totalCommission() {
            return commissionPerUnit.multiply(BigDecimal.valueOf(qty));
        }
    }

    private final ApiClient apiClient;
    private final ThermalReceiptService receiptService;
    private final HBox rootSplit = new HBox(16);

    // Left Catalog (Jasa + Sparepart)
    private final TextField txtCatalogSearch = new TextField();
    private final ComboBox<ServiceCatalogDto> cmbServiceCatalog = new ComboBox<>();
    private final TextField txtCustomServiceName = new TextField();
    private final TextField txtCustomServiceFee = new TextField();
    private final FlowPane catalogFlow = new FlowPane(12, 12);
    private List<SparepartDto> allParts = List.of();

    // Right Transaction Cart (No. Polisi + Mekanik HADIR, zero Nama Pelanggan / KM)
    private final TextField txtPlateNumber = new TextField();
    private final ComboBox<MechanicDto> cmbMechanic = new ComboBox<>();
    private final ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    private final TableView<CartItem> tblCart = new TableView<>(cartItems);

    private final TextField txtDiscount = new TextField("0");
    private final ComboBox<String> cmbMethod = new ComboBox<>();
    private final TextField txtCashReceived = new TextField("0");
    private final DatePicker dpDueDate = new DatePicker(LocalDate.now().plusDays(7));
    private final Label lblGrandTotal = new Label("Rp 0");
    private final Label lblChange = new Label("Kembalian: Rp 0");
    private final Label lblCommissionInfo = new Label("Komisi Mekanik: Rp 0");

    public PosCashierView(ApiClient apiClient) {
        this.apiClient = apiClient;
        this.receiptService = new ThermalReceiptService(apiClient.getConfig());
        buildUi();
        loadPosData();
    }

    public Parent getRoot() {
        return rootSplit;
    }

    public void focusBarcodeInput() {
        txtCatalogSearch.requestFocus();
        txtCatalogSearch.selectAll();
    }

    public void triggerCheckout() {
        executeCheckout();
    }

    private void buildUi() {
        rootSplit.setPadding(new Insets(2, 0, 8, 0));

        // LEFT: Jasa Servis Cepat + Katalog Sparepart
        VBox leftCatalog = new VBox(12);
        leftCatalog.getStyleClass().add("bento-card");
        HBox.setHgrow(leftCatalog, Priority.ALWAYS);

        HBox searchBar = new HBox(12);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        txtCatalogSearch.setPromptText("[F2] Scan Barcode, ketik SKU, atau cari sparepart...");
        HBox.setHgrow(txtCatalogSearch, Priority.ALWAYS);
        txtCatalogSearch.textProperty().addListener((o, a, b) -> renderCatalogCards());
        txtCatalogSearch.setOnAction(e -> handleBarcodeEnter());

        Button btnScanLookup = new Button("Cari / Scan", LucideIcons.search(15, Color.WHITE));
        btnScanLookup.getStyleClass().add("btn-primary");
        btnScanLookup.setOnAction(e -> handleBarcodeEnter());

        Button btnRefreshCat = new Button("Muat Ulang", LucideIcons.refreshCw(15, Color.web("#1B365D")));
        btnRefreshCat.getStyleClass().add("btn-outline");
        btnRefreshCat.setOnAction(e -> loadPosData());

        searchBar.getChildren().addAll(txtCatalogSearch, btnScanLookup, btnRefreshCat);

        // Bar Tambah Jasa Servis (Katalog atau Input Cepat)
        VBox serviceStrip = new VBox(8);
        serviceStrip.setPadding(new Insets(10, 12, 10, 12));
        serviceStrip.setStyle("-fx-background-color: #F4F9FC; -fx-background-radius: 10; -fx-border-color: #D7ECF5; -fx-border-radius: 10;");

        HBox svcRow1 = new HBox(10);
        svcRow1.setAlignment(Pos.CENTER_LEFT);
        cmbServiceCatalog.setPromptText("Pilih Jasa Servis Katalog...");
        HBox.setHgrow(cmbServiceCatalog, Priority.ALWAYS);
        cmbServiceCatalog.setMaxWidth(Double.MAX_VALUE);
        Button btnAddCatalogSvc = new Button("Jasa", LucideIcons.plus(15, Color.WHITE));
        btnAddCatalogSvc.getStyleClass().add("btn-primary");
        btnAddCatalogSvc.setOnAction(e -> addCatalogService());
        svcRow1.getChildren().addAll(LucideIcons.wrench(15, Color.web("#005A9C")), cmbServiceCatalog, btnAddCatalogSvc);

        HBox svcRow2 = new HBox(10);
        svcRow2.setAlignment(Pos.CENTER_LEFT);
        txtCustomServiceName.setPromptText("Atau input jasa cepat (mis: Stel Rantai)");
        HBox.setHgrow(txtCustomServiceName, Priority.ALWAYS);
        txtCustomServiceFee.setPromptText("Tarif Rp");
        txtCustomServiceFee.setPrefWidth(120);
        Button btnAddCustomSvc = new Button("Jasa Cepat", LucideIcons.plus(15, Color.web("#1B365D")));
        btnAddCustomSvc.getStyleClass().add("btn-cyan");
        btnAddCustomSvc.setOnAction(e -> addCustomService());
        svcRow2.getChildren().addAll(txtCustomServiceName, txtCustomServiceFee, btnAddCustomSvc);

        serviceStrip.getChildren().addAll(svcRow1, svcRow2);

        catalogFlow.setPadding(new Insets(4));
        ScrollPane catalogScroll = new ScrollPane(catalogFlow);
        catalogScroll.setFitToWidth(true);
        catalogScroll.setStyle("-fx-background-color: transparent; -fx-background: transparent;");
        VBox.setVgrow(catalogScroll, Priority.ALWAYS);

        leftCatalog.getChildren().addAll(searchBar, serviceStrip, catalogScroll);

        // RIGHT: Keranjang Transaksi (No. Polisi + Mekanik HADIR)
        VBox rightCart = new VBox(12);
        rightCart.getStyleClass().add("bento-card");
        rightCart.setPrefWidth(540);
        rightCart.setMinWidth(500);

        HBox cartHeader = new HBox(10);
        cartHeader.setAlignment(Pos.CENTER_LEFT);
        Label cTitle = new Label("Keranjang Transaksi");
        cTitle.getStyleClass().add("section-heading");
        Label modePill = new Label("JASA & PART");
        modePill.getStyleClass().add("kpi-tag-cyan");
        Region chSp = new Region();
        HBox.setHgrow(chSp, Priority.ALWAYS);
        Button btnResetCart = new Button("Bersihkan", LucideIcons.refreshCw(14, Color.web("#1B365D")));
        btnResetCart.getStyleClass().add("btn-outline");
        btnResetCart.setOnAction(e -> resetCart());
        cartHeader.getChildren().addAll(cTitle, modePill, chSp, btnResetCart);

        // 2-column 50%-50% HBox: No. Polisi / Plat Motor + Pilih Mekanik HADIR
        HBox plateMechanicRow = new HBox(12);
        plateMechanicRow.setAlignment(Pos.CENTER_LEFT);

        VBox colPlate = new VBox(4);
        HBox.setHgrow(colPlate, Priority.ALWAYS);
        colPlate.setMaxWidth(Double.MAX_VALUE);
        Label lblPlate = new Label("No. Polisi / Plat Motor");
        lblPlate.getStyleClass().add("kpi-title");
        txtPlateNumber.setPromptText("UMUM (atau mis. B 1234 XYZ)");
        txtPlateNumber.setMaxWidth(Double.MAX_VALUE);
        colPlate.getChildren().addAll(lblPlate, txtPlateNumber);

        VBox colMechanic = new VBox(4);
        HBox.setHgrow(colMechanic, Priority.ALWAYS);
        colMechanic.setMaxWidth(Double.MAX_VALUE);
        Label lblMech = new Label("Pilih Mekanik (HADIR)");
        lblMech.getStyleClass().add("kpi-title");
        cmbMechanic.setPromptText("Tanpa Mekanik (Part Retail)");
        cmbMechanic.setMaxWidth(Double.MAX_VALUE);
        cmbMechanic.setOnAction(e -> recalculateCommissions());
        colMechanic.getChildren().addAll(lblMech, cmbMechanic);

        colPlate.prefWidthProperty().bind(plateMechanicRow.widthProperty().subtract(12).divide(2));
        colMechanic.prefWidthProperty().bind(plateMechanicRow.widthProperty().subtract(12).divide(2));
        plateMechanicRow.getChildren().addAll(colPlate, colMechanic);

        configureCartTable();
        VBox.setVgrow(tblCart, Priority.ALWAYS);

        // Payment Footer
        VBox payFooter = new VBox(10);
        payFooter.setPadding(new Insets(12));
        payFooter.setStyle("-fx-background-color: #F4F9FC; -fx-background-radius: 10; -fx-border-color: #D7ECF5; -fx-border-radius: 10;");

        HBox payInputs = new HBox(10);
        payInputs.setAlignment(Pos.CENTER_LEFT);
        cmbMethod.getItems().setAll("CASH", "QRIS", "DEBIT", "TEMPO");
        cmbMethod.setValue("CASH");
        cmbMethod.setPrefWidth(110);
        cmbMethod.setOnAction(e -> updateTotals());

        txtDiscount.setPrefWidth(95);
        txtDiscount.setPromptText("Diskon");
        txtDiscount.textProperty().addListener((o, a, b) -> updateTotals());

        txtCashReceived.setPrefWidth(120);
        txtCashReceived.setPromptText("Tunai / DP");
        txtCashReceived.textProperty().addListener((o, a, b) -> updateTotals());

        dpDueDate.setPrefWidth(135);
        payInputs.getChildren().addAll(
                new VBox(3, new Label("Metode"), cmbMethod),
                new VBox(3, new Label("Diskon (Rp)"), txtDiscount),
                new VBox(3, new Label("Tunai / DP"), txtCashReceived),
                new VBox(3, new Label("Jatuh Tempo"), dpDueDate)
        );

        HBox totalCheckoutRow = new HBox(12);
        totalCheckoutRow.setAlignment(Pos.CENTER_LEFT);
        VBox totalBlock = new VBox(2);
        Label gtCap = new Label("TOTAL TAGIHAN");
        gtCap.getStyleClass().add("kpi-title");
        lblGrandTotal.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #1B365D;");
        lblChange.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #005A9C;");
        lblCommissionInfo.setStyle("-fx-font-size: 11px; -fx-font-weight: 600; -fx-text-fill: #4A6A8A;");
        totalBlock.getChildren().addAll(gtCap, lblGrandTotal, lblChange, lblCommissionInfo);

        Region tSp = new Region();
        HBox.setHgrow(tSp, Priority.ALWAYS);

        Button btnCheckout = new Button("Bayar & Cetak Struk [F12]", LucideIcons.printer(16, Color.WHITE));
        btnCheckout.getStyleClass().add("btn-primary");
        btnCheckout.setOnAction(e -> executeCheckout());

        totalCheckoutRow.getChildren().addAll(totalBlock, tSp, btnCheckout);
        payFooter.getChildren().addAll(payInputs, totalCheckoutRow);

        rightCart.getChildren().addAll(cartHeader, plateMechanicRow, tblCart, payFooter);
        rootSplit.getChildren().addAll(leftCatalog, rightCart);
    }

    private void renderCatalogCards() {
        String q = txtCatalogSearch.getText() == null ? "" : txtCatalogSearch.getText().trim().toLowerCase();
        catalogFlow.getChildren().clear();

        for (SparepartDto p : allParts) {
            if (!q.isEmpty()) {
                boolean match = p.partName().toLowerCase().contains(q)
                        || p.sku().toLowerCase().contains(q)
                        || (p.barcode() != null && p.barcode().toLowerCase().contains(q))
                        || (p.brand() != null && p.brand().toLowerCase().contains(q));
                if (!match) continue;
            }

            VBox card = new VBox(8);
            card.getStyleClass().add("pos-product-card");
            card.setPrefWidth(205);

            HBox top = new HBox(6);
            top.setAlignment(Pos.CENTER_LEFT);
            Label sku = new Label(p.sku());
            sku.setStyle("-fx-font-family: 'Consolas', monospace; -fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #005A9C;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label stockBadge = new Label("Stok: " + p.stockQty());
            stockBadge.getStyleClass().add(p.stockQty() <= p.minStockQty() ? "pos-stock-badge-low" : "pos-stock-badge-ok");
            top.getChildren().addAll(sku, sp, stockBadge);

            Label name = new Label(p.partName());
            name.setWrapText(true);
            name.setPrefHeight(36);
            name.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #1B365D;");

            Label brand = new Label(p.brand() + " • Rak " + p.rackLocation());
            brand.setStyle("-fx-font-size: 11px; -fx-text-fill: #4A6A8A;");

            HBox bottom = new HBox(6);
            bottom.setAlignment(Pos.CENTER_LEFT);
            Label price = new Label(UiHelpers.formatRupiah(p.sellingPrice()));
            price.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #005A9C;");
            Region bSp = new Region();
            HBox.setHgrow(bSp, Priority.ALWAYS);
            StackPane addBadge = new StackPane(LucideIcons.plus(14, Color.web("#1B365D")));
            addBadge.setPrefSize(26, 26);
            addBadge.setStyle("-fx-background-color: #A0E0EF; -fx-background-radius: 6;");
            bottom.getChildren().addAll(price, bSp, addBadge);

            card.getChildren().addAll(top, name, brand, bottom);
            card.setOnMouseClicked(e -> addOrIncrementPart(p, 1));
            catalogFlow.getChildren().add(card);
        }
    }

    private void configureCartTable() {
        UiHelpers.styleDataTable(tblCart);
        tblCart.setPlaceholder(new Label("Tambahkan Jasa Servis atau klik kartu Sparepart di kiri."));

        TableColumn<CartItem, String> cType = new TableColumn<>("TIPE");
        cType.setCellValueFactory(d -> new SimpleStringProperty(
                "SERVICE".equals(d.getValue().itemType()) ? "JASA" : "PART"));
        cType.setCellFactory(UiHelpers.statusBadgeCell());
        cType.setPrefWidth(72);

        TableColumn<CartItem, String> cName = new TableColumn<>("ITEM / JASA");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name()));
        cName.setPrefWidth(190);

        TableColumn<CartItem, String> cQty = new TableColumn<>("QTY");
        cQty.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().qty())));
        cQty.setPrefWidth(48);

        TableColumn<CartItem, String> cPrice = new TableColumn<>("HARGA");
        cPrice.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().unitPrice())));
        cPrice.setCellFactory(UiHelpers.currencyCell());
        cPrice.setPrefWidth(95);

        TableColumn<CartItem, String> cSub = new TableColumn<>("SUBTOTAL");
        cSub.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().subtotal())));
        cSub.setCellFactory(UiHelpers.currencyCell());
        cSub.setPrefWidth(100);

        TableColumn<CartItem, Void> cDel = new TableColumn<>("AKSI");
        cDel.setPrefWidth(54);
        cDel.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("", LucideIcons.trash2(15, Color.web("#1B365D")));
            {
                btn.getStyleClass().addAll("btn-ghost-icon", "btn-ghost-navy");
                btn.setTooltip(new Tooltip("Hapus dari keranjang"));
                btn.setOnAction(e -> {
                    cartItems.remove(getIndex());
                    updateTotals();
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setAlignment(Pos.CENTER);
            }
        });

        tblCart.getColumns().setAll(cType, cName, cQty, cPrice, cSub, cDel);
    }

    private void loadPosData() {
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/attendance/present-today", MechanicDto.class),
                list -> cmbMechanic.setItems(FXCollections.observableArrayList(list)),
                null
        );
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/services?activeOnly=true", ServiceCatalogDto.class),
                list -> cmbServiceCatalog.setItems(FXCollections.observableArrayList(list)),
                null
        );
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/spareparts?activeOnly=true", SparepartDto.class),
                list -> {
                    allParts = list;
                    renderCatalogCards();
                },
                null
        );
    }

    private void resetCart() {
        txtPlateNumber.clear();
        cmbMechanic.setValue(null);
        txtDiscount.setText("0");
        txtCashReceived.setText("0");
        cartItems.clear();
        updateTotals();
    }

    private void handleBarcodeEnter() {
        String code = txtCatalogSearch.getText().trim();
        if (code.isEmpty()) return;
        UiHelpers.runAsync(
                () -> apiClient.get("/api/v1/inventory/spareparts/lookup?code=" + ApiClient.encodeParam(code), SparepartDto.class),
                part -> {
                    addOrIncrementPart(part, 1);
                    txtCatalogSearch.clear();
                    txtCatalogSearch.requestFocus();
                },
                err -> UiHelpers.showError("Barcode/SKU Tidak Ditemukan", err.getMessage())
        );
    }

    private void addCatalogService() {
        ServiceCatalogDto svc = cmbServiceCatalog.getValue();
        if (svc == null) return;
        BigDecimal comm = computeServiceCommission(svc.standardFee(), svc.mechanicCommissionPct(), svc.commissionAmount());
        cartItems.add(new CartItem("SERVICE", svc.serviceId(), null, svc.serviceName(), 1, svc.standardFee(), comm));
        updateTotals();
    }

    private void addCustomService() {
        String name = txtCustomServiceName.getText().trim();
        BigDecimal fee = parseDecimalSafe(txtCustomServiceFee.getText());
        if (name.isEmpty() || fee.compareTo(BigDecimal.ZERO) <= 0) {
            UiHelpers.showError("Jasa Cepat Tidak Valid", "Isi nama jasa dan tarif lebih dari Rp 0.");
            return;
        }
        BigDecimal comm = computeServiceCommission(fee, BigDecimal.ZERO, BigDecimal.ZERO);
        cartItems.add(new CartItem("SERVICE", null, null, name, 1, fee, comm));
        txtCustomServiceName.clear();
        txtCustomServiceFee.clear();
        updateTotals();
    }

    private BigDecimal computeServiceCommission(BigDecimal fee, BigDecimal svcPct, BigDecimal fixedComm) {
        if (fixedComm != null && fixedComm.compareTo(BigDecimal.ZERO) > 0) {
            return fixedComm;
        }
        MechanicDto m = cmbMechanic.getValue();
        BigDecimal effectivePct = (svcPct != null && svcPct.compareTo(BigDecimal.ZERO) > 0)
                ? svcPct
                : (m != null ? m.defaultCommissionPct() : BigDecimal.valueOf(25));
        return fee.multiply(effectivePct).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
    }

    private void recalculateCommissions() {
        MechanicDto m = cmbMechanic.getValue();
        if (m != null) {
            for (int i = 0; i < cartItems.size(); i++) {
                CartItem ci = cartItems.get(i);
                if ("SERVICE".equals(ci.itemType()) && ci.serviceId() == null) {
                    BigDecimal newComm = ci.unitPrice().multiply(m.defaultCommissionPct())
                            .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                    cartItems.set(i, new CartItem("SERVICE", null, null, ci.name(), ci.qty(), ci.unitPrice(), newComm));
                }
            }
        }
        updateTotals();
    }

    private void addOrIncrementPart(SparepartDto part, int qty) {
        for (int i = 0; i < cartItems.size(); i++) {
            CartItem existing = cartItems.get(i);
            if ("PART".equals(existing.itemType()) && existing.partId() != null && existing.partId() == part.partId()) {
                cartItems.set(i, new CartItem("PART", null, part.partId(), part.partName(),
                        existing.qty() + qty, part.sellingPrice(), BigDecimal.ZERO));
                updateTotals();
                return;
            }
        }
        cartItems.add(new CartItem("PART", null, part.partId(), part.partName(), qty, part.sellingPrice(), BigDecimal.ZERO));
        updateTotals();
    }

    private BigDecimal computeGrandTotal() {
        BigDecimal sub = cartItems.stream().map(CartItem::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal disc = parseDecimalSafe(txtDiscount.getText());
        return sub.subtract(disc).max(BigDecimal.ZERO);
    }

    private void updateTotals() {
        BigDecimal gt = computeGrandTotal();
        lblGrandTotal.setText(UiHelpers.formatRupiah(gt));

        BigDecimal comm = cartItems.stream().map(CartItem::totalCommission).reduce(BigDecimal.ZERO, BigDecimal::add);
        lblCommissionInfo.setText("Estimasi Komisi Mekanik: " + UiHelpers.formatRupiah(comm));

        String method = cmbMethod.getValue() != null ? cmbMethod.getValue() : "CASH";
        if ("CASH".equals(method)) {
            BigDecimal rec = parseDecimalSafe(txtCashReceived.getText());
            BigDecimal chg = rec.subtract(gt).max(BigDecimal.ZERO);
            lblChange.setText("Kembalian: " + UiHelpers.formatRupiah(chg));
        } else if ("TEMPO".equals(method)) {
            BigDecimal dp = parseDecimalSafe(txtCashReceived.getText()).min(gt);
            lblChange.setText("Sisa Piutang Tempo: " + UiHelpers.formatRupiah(gt.subtract(dp)));
        } else {
            lblChange.setText("Pembayaran Non-Tunai (" + method + "): " + UiHelpers.formatRupiah(gt));
        }
    }

    private void executeCheckout() {
        if (cartItems.isEmpty()) {
            UiHelpers.showError("Keranjang Kosong", "Tambahkan jasa servis atau sparepart terlebih dahulu.");
            return;
        }
        boolean hasService = cartItems.stream().anyMatch(i -> "SERVICE".equals(i.itemType()));
        MechanicDto mech = cmbMechanic.getValue();
        if (hasService && mech == null) {
            UiHelpers.showError("Mekanik Wajib Dipilih", "Transaksi mengandung item Jasa Servis. Pilih mekanik HADIR terlebih dahulu.");
            return;
        }

        List<UnifiedPosItemRequest> reqItems = new ArrayList<>();
        for (CartItem ci : cartItems) {
            reqItems.add(new UnifiedPosItemRequest(
                    ci.itemType(), ci.serviceId(), ci.partId(),
                    ci.serviceId() == null && "SERVICE".equals(ci.itemType()) ? ci.name() : null,
                    ci.qty(), ci.unitPrice()
            ));
        }

        String plate = txtPlateNumber.getText().trim().isEmpty() ? "UMUM" : txtPlateNumber.getText().trim().toUpperCase();
        BigDecimal cashOrDp = parseDecimalSafe(txtCashReceived.getText());

        PosCheckoutRequest req = new PosCheckoutRequest(
                null,
                plate,
                mech != null ? mech.mechanicId() : null,
                reqItems,
                null,
                parseDecimalSafe(txtDiscount.getText()),
                cmbMethod.getValue(),
                cashOrDp,
                plate,
                "",
                dpDueDate.getValue(),
                "TEMPO".equals(cmbMethod.getValue()) ? cashOrDp : BigDecimal.ZERO,
                "Kasir & Servis (" + plate + ")"
        );

        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/pos/checkout", req, PosTransactionDto.class),
                tx -> {
                    UiHelpers.showReceiptDialog(receiptService, tx);
                    resetCart();
                    loadPosData();
                },
                err -> UiHelpers.showError("Checkout Gagal", err.getMessage())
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
