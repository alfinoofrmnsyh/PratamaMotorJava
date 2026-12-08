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

import java.time.LocalDate;
import java.time.LocalTime;

public class AttendanceView {

    private final ApiClient apiClient;
    private final VBox container = new VBox(16);
    private final ScrollPane scrollRoot;

    private final DatePicker dpDate = new DatePicker(LocalDate.now());
    private final TableView<AttendanceBoardRow> tblBoard = new TableView<>();
    private final TableView<AttendanceMonthlySummaryRow> tblMonthly = new TableView<>();

    public AttendanceView(ApiClient apiClient) {
        this.apiClient = apiClient;
        buildUi();
        this.scrollRoot = UiHelpers.wrapScroll(container);
        loadData();
    }

    public Parent getRoot() {
        return scrollRoot;
    }

    private void buildUi() {
        container.setPadding(new Insets(2, 4, 24, 2));

        HBox toolbar = new HBox(12);
        toolbar.getStyleClass().add("bento-card");
        toolbar.setAlignment(Pos.CENTER_LEFT);

        Label lblDate = new Label("Tanggal Absensi:");
        lblDate.setStyle("-fx-font-weight: bold;");
        dpDate.setOnAction(e -> loadData());

        Button btnRefresh = new Button("Muat Ulang", LucideIcons.refreshCw(15, Color.web("#1B365D")));
        btnRefresh.getStyleClass().add("btn-outline");
        btnRefresh.setOnAction(e -> loadData());

        Button btnAddMechanic = new Button("Tambah Mekanik", LucideIcons.plus(15, Color.web("#1B365D")));
        btnAddMechanic.getStyleClass().add("btn-cyan");
        btnAddMechanic.setVisible(SessionState.isAdmin());
        btnAddMechanic.setManaged(SessionState.isAdmin());
        btnAddMechanic.setOnAction(e -> MechanicModal.show(apiClient, null, this::loadData));

        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        Button btnHadir = new Button("Check-In HADIR", LucideIcons.checkCircle(15, Color.WHITE));
        btnHadir.getStyleClass().add("btn-primary");
        btnHadir.setOnAction(e -> markSelected("HADIR"));

        Button btnCheckOut = new Button("Check-Out", LucideIcons.clock(15, Color.web("#1B365D")));
        btnCheckOut.getStyleClass().add("btn-cyan");
        btnCheckOut.setOnAction(e -> markCheckOutSelected());

        Button btnIzin = new Button("IZIN");
        btnIzin.getStyleClass().add("btn-outline");
        btnIzin.setOnAction(e -> markSelected("IZIN"));

        Button btnSakit = new Button("SAKIT");
        btnSakit.getStyleClass().add("btn-outline");
        btnSakit.setOnAction(e -> markSelected("SAKIT"));

        Button btnAlpa = new Button("ALPA", LucideIcons.xCircle(15, Color.WHITE));
        btnAlpa.getStyleClass().add("btn-navy");
        btnAlpa.setOnAction(e -> markSelected("ALPA"));

        toolbar.getChildren().addAll(lblDate, dpDate, btnRefresh, btnAddMechanic, sp, btnHadir, btnCheckOut, btnIzin, btnSakit, btnAlpa);

        VBox dailyCard = new VBox(12);
        dailyCard.getStyleClass().add("bento-card");
        Label dTitle = new Label("Papan Absensi Mekanik Harian (Hanya Mekanik HADIR yang Dapat Ditugaskan ke SPK)");
        dTitle.getStyleClass().add("section-heading");
        configureBoardTable();
        dailyCard.getChildren().addAll(dTitle, tblBoard);

        VBox monthlyCard = new VBox(12);
        monthlyCard.getStyleClass().add("bento-card");
        Label mTitle = new Label("Rekapitulasi Kehadiran Bulan Berjalan");
        mTitle.getStyleClass().add("section-heading");
        configureMonthlyTable();
        monthlyCard.getChildren().addAll(mTitle, tblMonthly);

        container.getChildren().addAll(toolbar, dailyCard, monthlyCard);
    }

    private void configureBoardTable() {
        UiHelpers.styleDataTable(tblBoard);
        tblBoard.setPrefHeight(290);

        TableColumn<AttendanceBoardRow, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(95);

        TableColumn<AttendanceBoardRow, String> cName = new TableColumn<>("NAMA MEKANIK");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().fullName()));
        cName.setPrefWidth(200);

        TableColumn<AttendanceBoardRow, String> cSpec = new TableColumn<>("SPESIALISASI");
        cSpec.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().specialty()));
        cSpec.setPrefWidth(220);

        TableColumn<AttendanceBoardRow, String> cStatus = new TableColumn<>("STATUS");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status()));
        cStatus.setCellFactory(UiHelpers.statusBadgeCell());
        cStatus.setPrefWidth(110);

        TableColumn<AttendanceBoardRow, String> cIn = new TableColumn<>("JAM MASUK");
        cIn.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().checkInTime() != null ? d.getValue().checkInTime().toString() : "-"));
        cIn.setPrefWidth(115);

        TableColumn<AttendanceBoardRow, String> cOut = new TableColumn<>("JAM PULANG");
        cOut.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().checkOutTime() != null ? d.getValue().checkOutTime().toString() : "-"));
        cOut.setPrefWidth(115);

        TableColumn<AttendanceBoardRow, String> cNotes = new TableColumn<>("CATATAN");
        cNotes.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().notes()));
        cNotes.setPrefWidth(220);

        tblBoard.getColumns().setAll(cCode, cName, cSpec, cStatus, cIn, cOut, cNotes);
    }

    private void configureMonthlyTable() {
        UiHelpers.styleDataTable(tblMonthly);
        tblMonthly.setPrefHeight(240);

        TableColumn<AttendanceMonthlySummaryRow, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(100);

        TableColumn<AttendanceMonthlySummaryRow, String> cName = new TableColumn<>("NAMA MEKANIK");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().fullName()));
        cName.setPrefWidth(260);

        TableColumn<AttendanceMonthlySummaryRow, String> cH = new TableColumn<>("HADIR");
        cH.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().totalHadir())));
        cH.setPrefWidth(100);

        TableColumn<AttendanceMonthlySummaryRow, String> cI = new TableColumn<>("IZIN");
        cI.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().totalIzin())));
        cI.setPrefWidth(100);

        TableColumn<AttendanceMonthlySummaryRow, String> cS = new TableColumn<>("SAKIT");
        cS.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().totalSakit())));
        cS.setPrefWidth(100);

        TableColumn<AttendanceMonthlySummaryRow, String> cA = new TableColumn<>("ALPA");
        cA.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().totalAlpa())));
        cA.setPrefWidth(100);

        tblMonthly.getColumns().setAll(cCode, cName, cH, cI, cS, cA);
    }

    private void loadData() {
        LocalDate date = dpDate.getValue() != null ? dpDate.getValue() : LocalDate.now();
        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/attendance/daily?date=" + date, AttendanceBoardRow.class),
                rows -> tblBoard.setItems(FXCollections.observableArrayList(rows)),
                err -> UiHelpers.showError("Gagal Memuat Absensi", err.getMessage())
        );

        UiHelpers.runAsync(
                () -> apiClient.getList("/api/v1/attendance/monthly-summary?year=" + date.getYear()
                        + "&month=" + date.getMonthValue(), AttendanceMonthlySummaryRow.class),
                rows -> tblMonthly.setItems(FXCollections.observableArrayList(rows)),
                null
        );
    }

    private void markSelected(String status) {
        AttendanceBoardRow row = tblBoard.getSelectionModel().getSelectedItem();
        if (row == null) {
            UiHelpers.showError("Pilih Mekanik", "Klik baris mekanik terlebih dahulu.");
            return;
        }
        LocalDate date = dpDate.getValue() != null ? dpDate.getValue() : LocalDate.now();
        String inTime = "HADIR".equals(status) ? LocalTime.now().withNano(0).toString() : null;

        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/attendance",
                        new AttendanceUpsertRequest(row.mechanicId(), date, status, inTime, null,
                                "Update desktop (" + status + ")"),
                        AttendanceBoardRow.class),
                saved -> loadData(),
                err -> UiHelpers.showError("Gagal Menyimpan Absensi", err.getMessage())
        );
    }

    private void markCheckOutSelected() {
        AttendanceBoardRow row = tblBoard.getSelectionModel().getSelectedItem();
        if (row == null) {
            UiHelpers.showError("Pilih Mekanik", "Klik baris mekanik terlebih dahulu.");
            return;
        }
        LocalDate date = dpDate.getValue() != null ? dpDate.getValue() : LocalDate.now();
        String inTime = row.checkInTime() != null ? row.checkInTime().toString() : "08:00:00";
        String outTime = LocalTime.now().withNano(0).toString();

        UiHelpers.runAsync(
                () -> apiClient.post("/api/v1/attendance",
                        new AttendanceUpsertRequest(row.mechanicId(), date, "HADIR", inTime, outTime,
                                "Check-out bengkel"),
                        AttendanceBoardRow.class),
                saved -> loadData(),
                err -> UiHelpers.showError("Gagal Check-Out", err.getMessage())
        );
    }
}
