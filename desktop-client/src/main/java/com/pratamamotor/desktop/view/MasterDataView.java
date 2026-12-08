package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.*;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Modality;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Halaman Master Data Tersentralisasi dengan Tab Modern (shadcn/ui style):
 * 1. Sparepart & Stok (HPP Read-Only saat edit karena teraudit lewat Barang Masuk)
 * 2. Jasa Servis
 * 3. Data Mekanik
 * 4. Pengguna & Hak Akses (Role)
 */
public class MasterDataView {

    private final ApiClient apiClient;
    private final TabPane rootTabs = new TabPane();

    // Tab 1: Spareparts
    private final TextField txtSearchPart = new TextField();
    private final CheckBox chkLowOnly = new CheckBox("Stok Minimum Saja");
    private final TableView<SparepartDto> tblParts = new TableView<>();
    private List<CategoryDto> categories = List.of();

    // Tab 2: Jasa Servis
    private final TableView<ServiceCatalogDto> tblServices = new TableView<>();

    // Tab 3: Mekanik
    private final TableView<MechanicDto> tblMechanics = new TableView<>();

    // Tab 4: Pengguna
    private final TableView<UserInfo> tblUsers = new TableView<>();

    public MasterDataView(ApiClient apiClient) {
        this.apiClient = apiClient;
        buildTabs();
        loadAll();
    }

    public Parent getRoot() {
        return rootTabs;
    }

    private void buildTabs() {
        rootTabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab t1 = new Tab("Sparepart & Stok", UiHelpers.wrapScroll(buildSparepartsTab()));
        t1.setGraphic(LucideIcons.packageBox(15, Color.web("#1B365D")));

        Tab t2 = new Tab("Jasa Servis", UiHelpers.wrapScroll(buildServicesTab()));
        t2.setGraphic(LucideIcons.wrench(15, Color.web("#1B365D")));

        Tab t3 = new Tab("Data Mekanik", UiHelpers.wrapScroll(buildMechanicsTab()));
        t3.setGraphic(LucideIcons.users(15, Color.web("#1B365D")));

        rootTabs.getTabs().addAll(t1, t2, t3);

        if (SessionState.isAdmin()) {
            Tab t4 = new Tab("Pengguna & Hak Akses", UiHelpers.wrapScroll(buildUsersTab()));
            t4.setGraphic(LucideIcons.fileText(15, Color.web("#1B365D")));
            rootTabs.getTabs().add(t4);
        }
    }

    private VBox buildSparepartsTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        txtSearchPart.setPromptText("Cari Kode/Barcode, Nama Part, atau Merek...");
        txtSearchPart.setPrefWidth(300);
        txtSearchPart.setOnAction(e -> refreshSpareparts());
        chkLowOnly.setOnAction(e -> refreshSpareparts());

        Button btnSearch = new Button("Cari", LucideIcons.search(15, Color.WHITE));
        btnSearch.getStyleClass().add("btn-primary");
        btnSearch.setOnAction(e -> refreshSpareparts());

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button btnAddPart = new Button("Tambah Sparepart", LucideIcons.plus(15, Color.WHITE));
        btnAddPart.getStyleClass().add("btn-primary");
        btnAddPart.setVisible(SessionState.isAdmin());
        btnAddPart.setManaged(SessionState.isAdmin());
        btnAddPart.setOnAction(e -> showSparepartModal(null));

        bar.getChildren().addAll(txtSearchPart, chkLowOnly, btnSearch, sp, btnAddPart);

        VBox card = new VBox(12);
        card.getStyleClass().add("bento-card");
        UiHelpers.styleDataTable(tblParts);
        tblParts.setPrefHeight(540);

        TableColumn<SparepartDto, String> cSku = new TableColumn<>("KODE / BARCODE");
        cSku.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().sku()));
        cSku.setCellFactory(UiHelpers.codeCell());
        cSku.setPrefWidth(115);

        TableColumn<SparepartDto, String> cName = new TableColumn<>("NAMA PART");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partName()));
        cName.setPrefWidth(220);

        TableColumn<SparepartDto, String> cCat = new TableColumn<>("KATEGORI");
        cCat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().categoryName()));
        cCat.setPrefWidth(120);

        TableColumn<SparepartDto, String> cHpp = new TableColumn<>("HPP (TERAUDIT)");
        cHpp.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().purchasePrice())));
        cHpp.setCellFactory(UiHelpers.currencyCell());
        cHpp.setPrefWidth(120);

        TableColumn<SparepartDto, String> cSell = new TableColumn<>("HARGA JUAL");
        cSell.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().sellingPrice())));
        cSell.setCellFactory(UiHelpers.currencyCell());
        cSell.setPrefWidth(120);

        TableColumn<SparepartDto, String> cMin = new TableColumn<>("STOK MIN");
        cMin.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().minStockQty())));
        cMin.setPrefWidth(80);

        TableColumn<SparepartDto, String> cNow = new TableColumn<>("STOK");
        cNow.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().stockQty())));
        cNow.setPrefWidth(70);

        TableColumn<SparepartDto, String> cStat = new TableColumn<>("STATUS");
        cStat.setCellValueFactory(d -> {
            var p = d.getValue();
            if (!p.active()) return new SimpleStringProperty("NONAKTIF");
            return new SimpleStringProperty(p.stockQty() <= p.minStockQty() ? "MENIPIS" : "AMAN");
        });
        cStat.setCellFactory(UiHelpers.statusBadgeCell());
        cStat.setPrefWidth(95);

        tblParts.getColumns().setAll(cSku, cName, cCat, cHpp, cSell, cMin, cNow, cStat);

        if (SessionState.isAdmin()) {
            TableColumn<SparepartDto, Void> cAct = new TableColumn<>("AKSI");
            cAct.setPrefWidth(88);
            cAct.setCellFactory(col -> new TableCell<>() {
                private final Button btnEdit = new Button("", LucideIcons.pencil(15, Color.web("#005A9C")));
                private final Button btnDel = new Button("", LucideIcons.trash2(15, Color.web("#1B365D")));
                private final HBox box = new HBox(4, btnEdit, btnDel);
                {
                    box.setAlignment(Pos.CENTER);
                    btnEdit.getStyleClass().add("btn-ghost-icon");
                    btnEdit.setTooltip(new Tooltip("Edit Sparepart"));
                    btnEdit.setOnAction(e -> showSparepartModal(getTableView().getItems().get(getIndex())));

                    btnDel.getStyleClass().addAll("btn-ghost-icon", "btn-ghost-navy");
                    btnDel.setTooltip(new Tooltip("Nonaktifkan Sparepart"));
                    btnDel.setOnAction(e -> deactivatePart(getTableView().getItems().get(getIndex())));
                }
                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic(empty ? null : box);
                }
            });
            tblParts.getColumns().add(cAct);
        }

        card.getChildren().add(tblParts);
        page.getChildren().addAll(bar, card);
        return page;
    }

    private VBox buildServicesTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Master Katalog Jasa Servis & Tarif Komisi");
        title.getStyleClass().add("section-heading");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button btnAdd = new Button("Tambah Jasa Servis", LucideIcons.plus(15, Color.WHITE));
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setVisible(SessionState.isAdmin());
        btnAdd.setManaged(SessionState.isAdmin());
        btnAdd.setOnAction(e -> showServiceModal(null));
        bar.getChildren().addAll(title, sp, btnAdd);

        VBox card = new VBox(12);
        card.getStyleClass().add("bento-card");
        UiHelpers.styleDataTable(tblServices);
        tblServices.setPrefHeight(540);

        TableColumn<ServiceCatalogDto, String> cCode = new TableColumn<>("KODE JASA");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().serviceCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(110);

        TableColumn<ServiceCatalogDto, String> cName = new TableColumn<>("NAMA JASA SERVIS");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().serviceName()));
        cName.setPrefWidth(260);

        TableColumn<ServiceCatalogDto, String> cCat = new TableColumn<>("KATEGORI");
        cCat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().categoryLabel()));
        cCat.setPrefWidth(135);

        TableColumn<ServiceCatalogDto, String> cFee = new TableColumn<>("TARIF JASA");
        cFee.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().standardFee())));
        cFee.setCellFactory(UiHelpers.currencyCell());
        cFee.setPrefWidth(125);

        TableColumn<ServiceCatalogDto, String> cPct = new TableColumn<>("KOMISI %");
        cPct.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicCommissionPct() + "%"));
        cPct.setPrefWidth(85);

        TableColumn<ServiceCatalogDto, String> cComm = new TableColumn<>("NOMINAL KOMISI");
        cComm.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().commissionAmount())));
        cComm.setCellFactory(UiHelpers.currencyCell());
        cComm.setPrefWidth(130);

        TableColumn<ServiceCatalogDto, String> cStat = new TableColumn<>("STATUS");
        cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().active() ? "AMAN" : "NONAKTIF"));
        cStat.setCellFactory(UiHelpers.statusBadgeCell());
        cStat.setPrefWidth(95);

        tblServices.getColumns().setAll(cCode, cName, cCat, cFee, cPct, cComm, cStat);

        if (SessionState.isAdmin()) {
            TableColumn<ServiceCatalogDto, Void> cAct = new TableColumn<>("AKSI");
            cAct.setPrefWidth(64);
            cAct.setCellFactory(col -> new TableCell<>() {
                private final Button btnEdit = new Button("", LucideIcons.pencil(15, Color.web("#005A9C")));
                {
                    btnEdit.getStyleClass().add("btn-ghost-icon");
                    btnEdit.setTooltip(new Tooltip("Edit Jasa Servis"));
                    btnEdit.setOnAction(e -> showServiceModal(getTableView().getItems().get(getIndex())));
                }
                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic(empty ? null : btnEdit);
                    setAlignment(Pos.CENTER);
                }
            });
            tblServices.getColumns().add(cAct);
        }

        card.getChildren().add(tblServices);
        page.getChildren().addAll(bar, card);
        return page;
    }

    private VBox buildMechanicsTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Master Data Mekanik Bengkel");
        title.getStyleClass().add("section-heading");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button btnAdd = new Button("Tambah Mekanik", LucideIcons.plus(15, Color.WHITE));
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setVisible(SessionState.isAdmin());
        btnAdd.setManaged(SessionState.isAdmin());
        btnAdd.setOnAction(e -> MechanicModal.show(apiClient, null, this::loadAll));
        bar.getChildren().addAll(title, sp, btnAdd);

        VBox card = new VBox(12);
        card.getStyleClass().add("bento-card");
        UiHelpers.styleDataTable(tblMechanics);
        tblMechanics.setPrefHeight(540);

        TableColumn<MechanicDto, String> cCode = new TableColumn<>("KODE MEKANIK");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(120);

        TableColumn<MechanicDto, String> cName = new TableColumn<>("NAMA LENGKAP");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().fullName()));
        cName.setPrefWidth(210);

        TableColumn<MechanicDto, String> cSpec = new TableColumn<>("SPESIALISASI");
        cSpec.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().specialty()));
        cSpec.setPrefWidth(210);

        TableColumn<MechanicDto, String> cPhone = new TableColumn<>("NO. HP");
        cPhone.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().phone()));
        cPhone.setPrefWidth(135);

        TableColumn<MechanicDto, String> cPct = new TableColumn<>("KOMISI DEFAULT");
        cPct.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().defaultCommissionPct() + "%"));
        cPct.setPrefWidth(115);

        TableColumn<MechanicDto, String> cStat = new TableColumn<>("STATUS");
        cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().active() ? "AMAN" : "NONAKTIF"));
        cStat.setCellFactory(UiHelpers.statusBadgeCell());
        cStat.setPrefWidth(95);

        tblMechanics.getColumns().setAll(cCode, cName, cSpec, cPhone, cPct, cStat);

        if (SessionState.isAdmin()) {
            TableColumn<MechanicDto, Void> cAct = new TableColumn<>("AKSI");
            cAct.setPrefWidth(64);
            cAct.setCellFactory(col -> new TableCell<>() {
                private final Button btnEdit = new Button("", LucideIcons.pencil(15, Color.web("#005A9C")));
                {
                    btnEdit.getStyleClass().add("btn-ghost-icon");
                    btnEdit.setTooltip(new Tooltip("Edit Mekanik"));
                    btnEdit.setOnAction(e -> MechanicModal.show(apiClient, getTableView().getItems().get(getIndex()), MasterDataView.this::loadAll));
                }
                @Override
                protected void updateItem(Void item, boolean empty) {
                    super.updateItem(item, empty);
                    setGraphic(empty ? null : btnEdit);
                    setAlignment(Pos.CENTER);
                }
            });
            tblMechanics.getColumns().add(cAct);
        }

        card.getChildren().add(tblMechanics);
        page.getChildren().addAll(bar, card);
        return page;
    }

    private VBox buildUsersTab() {
        VBox page = new VBox(16);
        page.setPadding(new Insets(14, 4, 24, 4));

        HBox bar = new HBox(12);
        bar.getStyleClass().add("bento-card");
        bar.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Pengguna Sistem & Hak Akses (Role)");
        title.getStyleClass().add("section-heading");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button btnAdd = new Button("Tambah Pengguna", LucideIcons.plus(15, Color.WHITE));
        btnAdd.getStyleClass().add("btn-primary");
        btnAdd.setOnAction(e -> showUserModal(null));
        bar.getChildren().addAll(title, sp, btnAdd);

        VBox card = new VBox(12);
        card.getStyleClass().add("bento-card");
        UiHelpers.styleDataTable(tblUsers);
        tblUsers.setPrefHeight(540);

        TableColumn<UserInfo, String> cUn = new TableColumn<>("USERNAME");
        cUn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().username()));
        cUn.setCellFactory(UiHelpers.codeCell());
        cUn.setPrefWidth(160);

        TableColumn<UserInfo, String> cFn = new TableColumn<>("NAMA LENGKAP");
        cFn.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().fullName()));
        cFn.setPrefWidth(260);

        TableColumn<UserInfo, String> cRl = new TableColumn<>("ROLE");
        cRl.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().role()));
        cRl.setCellFactory(UiHelpers.codeCell());
        cRl.setPrefWidth(160);

        TableColumn<UserInfo, String> cStat = new TableColumn<>("STATUS");
        cStat.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().active() ? "AMAN" : "NONAKTIF"));
        cStat.setCellFactory(UiHelpers.statusBadgeCell());
        cStat.setPrefWidth(110);

        TableColumn<UserInfo, Void> cAct = new TableColumn<>("AKSI / RESET PW");
        cAct.setPrefWidth(110);
        cAct.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit = new Button("", LucideIcons.pencil(15, Color.web("#005A9C")));
            {
                btnEdit.getStyleClass().add("btn-ghost-icon");
                btnEdit.setTooltip(new Tooltip("Edit Role / Reset Password"));
                btnEdit.setOnAction(e -> showUserModal(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btnEdit);
                setAlignment(Pos.CENTER);
            }
        });

        tblUsers.getColumns().setAll(cUn, cFn, cRl, cStat, cAct);
        card.getChildren().add(tblUsers);
        page.getChildren().addAll(bar, card);
        return page;
    }

    private void showSparepartModal(SparepartDto existing) {
        Dialog<Void> dlg = createStyledDialog(existing == null ? "Tambah Sparepart Baru" : "Edit Sparepart — " + existing.sku());
        VBox box = new VBox(12);
        box.setPadding(new Insets(16, 20, 14, 20));
        box.setPrefWidth(480);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        ComboBox<CategoryDto> cmbCat = new ComboBox<>(FXCollections.observableArrayList(categories));
        cmbCat.setMaxWidth(Double.MAX_VALUE);
        if (existing != null) {
            categories.stream().filter(c -> c.categoryId() == existing.categoryId()).findFirst().ifPresent(cmbCat::setValue);
        } else if (!categories.isEmpty()) {
            cmbCat.setValue(categories.getFirst());
        }

        TextField txtSku = new TextField(existing != null ? existing.sku() : "");
        TextField txtName = new TextField(existing != null ? existing.partName() : "");
        TextField txtBrand = new TextField(existing != null ? existing.brand() : "");
        TextField txtHpp = new TextField(existing != null ? existing.purchasePrice().toPlainString() : "0");
        if (existing != null) {
            txtHpp.setEditable(false);
            txtHpp.setStyle("-fx-background-color: #F4F9FC; -fx-text-fill: #4A6A8A;");
        }
        TextField txtSell = new TextField(existing != null ? existing.sellingPrice().toPlainString() : "0");
        TextField txtStock = new TextField(existing != null ? String.valueOf(existing.stockQty()) : "0");
        if (existing != null) {
            txtStock.setEditable(false);
            txtStock.setStyle("-fx-background-color: #F4F9FC; -fx-text-fill: #4A6A8A;");
        }
        TextField txtMin = new TextField(existing != null ? String.valueOf(existing.minStockQty()) : "5");
        TextField txtRack = new TextField(existing != null ? existing.rackLocation() : "R-A1");
        CheckBox chkActive = new CheckBox("Sparepart Aktif");
        chkActive.setSelected(existing == null || existing.active());

        grid.add(new Label("Kategori *"), 0, 0); grid.add(cmbCat, 1, 0);
        grid.add(new Label("Kode / Barcode *"), 0, 1); grid.add(txtSku, 1, 1);
        grid.add(new Label("Nama Part *"), 0, 2); grid.add(txtName, 1, 2);
        grid.add(new Label("Merek"), 0, 3); grid.add(txtBrand, 1, 3);
        grid.add(new Label(existing != null ? "HPP (Teraudit)" : "HPP Awal"), 0, 4); grid.add(txtHpp, 1, 4);
        grid.add(new Label("Harga Jual *"), 0, 5); grid.add(txtSell, 1, 5);
        grid.add(new Label("Stok Saat Ini"), 0, 6); grid.add(txtStock, 1, 6);
        grid.add(new Label("Stok Minimum *"), 0, 7); grid.add(txtMin, 1, 7);
        grid.add(new Label("Lokasi Rak"), 0, 8); grid.add(txtRack, 1, 8);
        grid.add(new Label("Status"), 0, 9); grid.add(chkActive, 1, 9);
        GridPane.setHgrow(cmbCat, Priority.ALWAYS);
        GridPane.setHgrow(txtName, Priority.ALWAYS);

        Label note = new Label(existing != null ? "Catatan: Perubahan HPP dan penambahan stok dilakukan melalui menu Barang Masuk (Restock)." : "");
        note.setWrapText(true);
        note.setStyle("-fx-font-size: 11px; -fx-text-fill: #005A9C;");

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button btnCancel = new Button("Batal");
        btnCancel.getStyleClass().add("btn-outline");
        btnCancel.setOnAction(e -> dlg.close());

        Button btnSave = new Button("Simpan Sparepart", LucideIcons.check(15, Color.WHITE));
        btnSave.getStyleClass().add("btn-primary");
        btnSave.setOnAction(e -> {
            if (cmbCat.getValue() == null || txtSku.getText().trim().isEmpty() || txtName.getText().trim().isEmpty()) {
                UiHelpers.showError("Validasi", "Kategori, Kode, dan Nama Part wajib diisi.");
                return;
            }
            SaveSparepartRequest req = new SaveSparepartRequest(
                    existing != null ? existing.partId() : null,
                    cmbCat.getValue().categoryId(),
                    txtSku.getText().trim(),
                    txtSku.getText().trim(),
                    txtName.getText().trim(),
                    txtBrand.getText().trim(),
                    "Universal",
                    existing != null ? existing.purchasePrice() : parseDecimalSafe(txtHpp.getText()),
                    parseDecimalSafe(txtSell.getText()),
                    existing != null ? existing.stockQty() : parseIntSafe(txtStock.getText(), 0),
                    parseIntSafe(txtMin.getText(), 5),
                    txtRack.getText().trim(),
                    chkActive.isSelected()
            );
            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/master/spareparts", req, SparepartDto.class),
                    saved -> {
                        dlg.close();
                        loadAll();
                    },
                    err -> UiHelpers.showError("Gagal Simpan", err.getMessage())
            );
        });
        actions.getChildren().addAll(btnCancel, btnSave);

        box.getChildren().addAll(grid, note, actions);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void showServiceModal(ServiceCatalogDto existing) {
        Dialog<Void> dlg = createStyledDialog(existing == null ? "Tambah Jasa Servis Baru" : "Edit Jasa Servis — " + existing.serviceCode());
        VBox box = new VBox(12);
        box.setPadding(new Insets(16, 20, 14, 20));
        box.setPrefWidth(460);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        TextField txtCode = new TextField(existing != null ? existing.serviceCode() : "");
        TextField txtName = new TextField(existing != null ? existing.serviceName() : "");
        TextField txtCat = new TextField(existing != null ? existing.categoryLabel() : "Servis Berkala");
        TextField txtFee = new TextField(existing != null ? existing.standardFee().toPlainString() : "0");
        TextField txtPct = new TextField(existing != null ? existing.mechanicCommissionPct().toPlainString() : "25");
        TextField txtComm = new TextField(existing != null ? existing.commissionAmount().toPlainString() : "0");
        CheckBox chkActive = new CheckBox("Jasa Servis Aktif");
        chkActive.setSelected(existing == null || existing.active());

        grid.add(new Label("Kode Jasa *"), 0, 0); grid.add(txtCode, 1, 0);
        grid.add(new Label("Nama Jasa Servis *"), 0, 1); grid.add(txtName, 1, 1);
        grid.add(new Label("Kategori *"), 0, 2); grid.add(txtCat, 1, 2);
        grid.add(new Label("Tarif Jasa (Rp) *"), 0, 3); grid.add(txtFee, 1, 3);
        grid.add(new Label("Komisi (%)"), 0, 4); grid.add(txtPct, 1, 4);
        grid.add(new Label("Komisi Tetap (Rp)"), 0, 5); grid.add(txtComm, 1, 5);
        grid.add(new Label("Status"), 0, 6); grid.add(chkActive, 1, 6);
        GridPane.setHgrow(txtName, Priority.ALWAYS);

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button btnCancel = new Button("Batal");
        btnCancel.getStyleClass().add("btn-outline");
        btnCancel.setOnAction(e -> dlg.close());

        Button btnSave = new Button("Simpan Jasa", LucideIcons.check(15, Color.WHITE));
        btnSave.getStyleClass().add("btn-primary");
        btnSave.setOnAction(e -> {
            SaveServiceCatalogRequest req = new SaveServiceCatalogRequest(
                    existing != null ? existing.serviceId() : null,
                    txtCode.getText().trim(),
                    txtName.getText().trim(),
                    txtCat.getText().trim(),
                    parseDecimalSafe(txtFee.getText()),
                    parseDecimalSafe(txtPct.getText()),
                    parseDecimalSafe(txtComm.getText()),
                    30,
                    chkActive.isSelected()
            );
            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/master/services", req, ServiceCatalogDto.class),
                    saved -> {
                        dlg.close();
                        loadAll();
                    },
                    err -> UiHelpers.showError("Gagal Simpan Jasa", err.getMessage())
            );
        });
        actions.getChildren().addAll(btnCancel, btnSave);

        box.getChildren().addAll(grid, actions);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private void showUserModal(UserInfo existing) {
        Dialog<Void> dlg = createStyledDialog(existing == null ? "Tambah Pengguna Baru" : "Edit Pengguna & Reset Password");
        VBox box = new VBox(12);
        box.setPadding(new Insets(16, 20, 14, 20));
        box.setPrefWidth(440);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        TextField txtUn = new TextField(existing != null ? existing.username() : "");
        TextField txtFn = new TextField(existing != null ? existing.fullName() : "");
        PasswordField txtPw = new PasswordField();
        txtPw.setPromptText(existing == null ? "Password wajib diisi" : "Kosongkan jika tidak reset password");

        ComboBox<String> cmbRole = new ComboBox<>();
        cmbRole.getItems().setAll("ADMIN", "CASHIER", "SERVICE_ADVISOR");
        cmbRole.setValue(existing != null ? existing.role() : "CASHIER");
        cmbRole.setMaxWidth(Double.MAX_VALUE);

        CheckBox chkActive = new CheckBox("Akun Pengguna Aktif");
        chkActive.setSelected(existing == null || existing.active());

        grid.add(new Label("Username *"), 0, 0); grid.add(txtUn, 1, 0);
        grid.add(new Label("Nama Lengkap *"), 0, 1); grid.add(txtFn, 1, 1);
        grid.add(new Label("Role *"), 0, 2); grid.add(cmbRole, 1, 2);
        grid.add(new Label(existing == null ? "Password *" : "Reset Password"), 0, 3); grid.add(txtPw, 1, 3);
        grid.add(new Label("Status"), 0, 4); grid.add(chkActive, 1, 4);
        GridPane.setHgrow(txtFn, Priority.ALWAYS);
        GridPane.setHgrow(cmbRole, Priority.ALWAYS);

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);
        Button btnCancel = new Button("Batal");
        btnCancel.getStyleClass().add("btn-outline");
        btnCancel.setOnAction(e -> dlg.close());

        Button btnSave = new Button("Simpan Pengguna", LucideIcons.check(15, Color.WHITE));
        btnSave.getStyleClass().add("btn-primary");
        btnSave.setOnAction(e -> {
            SaveUserRequest req = new SaveUserRequest(
                    existing != null ? existing.userId() : null,
                    txtUn.getText().trim(),
                    txtPw.getText(),
                    txtFn.getText().trim(),
                    cmbRole.getValue(),
                    chkActive.isSelected()
            );
            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/master/users", req, UserInfo.class),
                    saved -> {
                        dlg.close();
                        loadAll();
                    },
                    err -> UiHelpers.showError("Gagal Simpan Pengguna", err.getMessage())
            );
        });
        actions.getChildren().addAll(btnCancel, btnSave);

        box.getChildren().addAll(grid, actions);
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }

    private Dialog<Void> createStyledDialog(String title) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle(title);
        DialogPane pane = dialog.getDialogPane();
        String css = Objects.requireNonNull(getClass().getResource("/css/bento-theme.css")).toExternalForm();
        pane.getStylesheets().add(css);
        pane.setStyle("-fx-background-color: #FFFFFF;");
        pane.getButtonTypes().add(ButtonType.CLOSE);
        pane.lookupButton(ButtonType.CLOSE).setVisible(false);
        pane.lookupButton(ButtonType.CLOSE).setManaged(false);
        return dialog;
    }

    private void deactivatePart(SparepartDto sel) {
        if (!UiHelpers.confirm("Konfirmasi", "Nonaktifkan sparepart '" + sel.partName() + "'?")) return;
        SaveSparepartRequest req = new SaveSparepartRequest(
                sel.partId(), sel.categoryId(), sel.sku(), sel.barcode(), sel.partName(),
                sel.brand(), sel.compatibleMotors(), sel.purchasePrice(), sel.sellingPrice(),
                sel.stockQty(), sel.minStockQty(), sel.rackLocation(), false
        );
        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/master/spareparts", req, SparepartDto.class),
                saved -> loadAll(),
                err -> UiHelpers.showError("Gagal Menonaktifkan", err.getMessage())
        );
    }

    private void loadAll() {
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/categories", CategoryDto.class),
                list -> categories = list,
                null
        );
        refreshSpareparts();
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/services?activeOnly=false", ServiceCatalogDto.class),
                list -> tblServices.setItems(FXCollections.observableArrayList(list)),
                null
        );
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/mechanics?activeOnly=false", MechanicDto.class),
                list -> tblMechanics.setItems(FXCollections.observableArrayList(list)),
                null
        );
        if (SessionState.isAdmin()) {
            UiHelpers.runAsync(
                    () -> apiClient.getList("/api/v1/master/users", UserInfo.class),
                    list -> tblUsers.setItems(FXCollections.observableArrayList(list)),
                    null
            );
        }
    }

    private void refreshSpareparts() {
        String q = ApiClient.encodeParam(txtSearchPart.getText().trim());
        boolean low = chkLowOnly.isSelected();
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/master/spareparts?search=" + q + "&lowStockOnly=" + low + "&activeOnly=false", SparepartDto.class),
                list -> tblParts.setItems(FXCollections.observableArrayList(list)),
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
