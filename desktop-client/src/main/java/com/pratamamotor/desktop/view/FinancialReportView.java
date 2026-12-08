package com.pratamamotor.desktop.view;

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

public class FinancialReportView {

    private final ApiClient apiClient;
    private final VBox container = new VBox(16);
    private final ScrollPane scrollRoot;

    private final DatePicker dpFrom = new DatePicker(LocalDate.now().withDayOfMonth(1));
    private final DatePicker dpTo = new DatePicker(LocalDate.now());
    private final HBox kpiRow = new HBox(12);
    private final TableView<MechanicCommissionRow> tblCommissions = new TableView<>();
    private final TableView<DailyFinancialRow> tblDaily = new TableView<>();

    public FinancialReportView(ApiClient apiClient) {
        this.apiClient = apiClient;
        buildUi();
        this.scrollRoot = UiHelpers.wrapScroll(container);
        loadReport();
    }

    public Parent getRoot() {
        return scrollRoot;
    }

    private void buildUi() {
        container.setPadding(new Insets(2, 4, 24, 2));

        HBox filterBar = new HBox(12);
        filterBar.getStyleClass().add("bento-card");
        filterBar.setAlignment(Pos.CENTER_LEFT);

        Button btnLoad = new Button("Tampilkan Laporan", LucideIcons.fileText(15, Color.WHITE));
        btnLoad.getStyleClass().add("btn-primary");
        btnLoad.setOnAction(e -> loadReport());

        filterBar.getChildren().addAll(
                new Label("Dari Tanggal:"), dpFrom,
                new Label("Sampai Tanggal:"), dpTo,
                btnLoad
        );

        HBox splitTables = new HBox(16);

        VBox commCard = new VBox(12);
        commCard.getStyleClass().add("bento-card");
        HBox.setHgrow(commCard, Priority.ALWAYS);
        Label cTitle = new Label("Rekap Pembayaran Komisi per Mekanik");
        cTitle.getStyleClass().add("section-heading");
        UiHelpers.styleDataTable(tblCommissions);
        tblCommissions.setPrefHeight(380);

        TableColumn<MechanicCommissionRow, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(80);
        TableColumn<MechanicCommissionRow, String> cName = new TableColumn<>("NAMA MEKANIK");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicName()));
        cName.setPrefWidth(175);
        TableColumn<MechanicCommissionRow, String> cSpk = new TableColumn<>("SPK");
        cSpk.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().totalSpkCount())));
        cSpk.setPrefWidth(55);
        TableColumn<MechanicCommissionRow, String> cLabor = new TableColumn<>("TOTAL JASA");
        cLabor.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().totalLaborRevenue())));
        cLabor.setCellFactory(UiHelpers.currencyCell());
        cLabor.setPrefWidth(125);
        TableColumn<MechanicCommissionRow, String> cComm = new TableColumn<>("KOMISI MEKANIK");
        cComm.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().totalCommissionAmount())));
        cComm.setCellFactory(UiHelpers.currencyCell());
        cComm.setPrefWidth(135);
        tblCommissions.getColumns().setAll(cCode, cName, cSpk, cLabor, cComm);
        commCard.getChildren().addAll(cTitle, tblCommissions);

        VBox dailyCard = new VBox(12);
        dailyCard.getStyleClass().add("bento-card");
        HBox.setHgrow(dailyCard, Priority.ALWAYS);
        Label dTitle = new Label("Rincian Omzet & Laba Kotor Harian");
        dTitle.getStyleClass().add("section-heading");
        UiHelpers.styleDataTable(tblDaily);
        tblDaily.setPrefHeight(380);

        TableColumn<DailyFinancialRow, String> dDt = new TableColumn<>("TANGGAL");
        dDt.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().date().toString()));
        dDt.setCellFactory(UiHelpers.codeCell());
        dDt.setPrefWidth(105);
        TableColumn<DailyFinancialRow, String> dOmz = new TableColumn<>("OMZET");
        dOmz.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().omzet())));
        dOmz.setCellFactory(UiHelpers.currencyCell());
        dOmz.setPrefWidth(115);
        TableColumn<DailyFinancialRow, String> dHpp = new TableColumn<>("HPP");
        dHpp.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().hppSparepart())));
        dHpp.setCellFactory(UiHelpers.currencyCell());
        dHpp.setPrefWidth(105);
        TableColumn<DailyFinancialRow, String> dKom = new TableColumn<>("KOMISI");
        dKom.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().komisiMekanik())));
        dKom.setCellFactory(UiHelpers.currencyCell());
        dKom.setPrefWidth(100);
        TableColumn<DailyFinancialRow, String> dLaba = new TableColumn<>("LABA BERSIH");
        dLaba.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().labaKotorBersih())));
        dLaba.setCellFactory(UiHelpers.currencyCell());
        dLaba.setPrefWidth(120);
        tblDaily.getColumns().setAll(dDt, dOmz, dHpp, dKom, dLaba);
        dailyCard.getChildren().addAll(dTitle, tblDaily);

        splitTables.getChildren().addAll(commCard, dailyCard);
        container.getChildren().addAll(filterBar, kpiRow, splitTables);
    }

    private void loadReport() {
        LocalDate from = dpFrom.getValue() != null ? dpFrom.getValue() : LocalDate.now().withDayOfMonth(1);
        LocalDate to = dpTo.getValue() != null ? dpTo.getValue() : LocalDate.now();
        UiHelpers.runAsync(
                () -> apiClient.get("/api/v1/finance/report?fromDate=" + from + "&toDate=" + to, FinancialSummaryResponse.class),
                res -> {
                    kpiRow.getChildren().setAll(
                            UiHelpers.createKpiCard("Total Omzet", UiHelpers.formatRupiah(res.totalOmzet()),
                                    res.totalTransaksi() + " Transaksi POS", "#005A9C"),
                            UiHelpers.createKpiCard("Total HPP Sparepart", UiHelpers.formatRupiah(res.totalHppSparepart()),
                                    "Modal pokok sparepart terjual", "#1B365D"),
                            UiHelpers.createKpiCard("Total Komisi Mekanik", UiHelpers.formatRupiah(res.totalKomisiMekanik()),
                                    res.totalSpkLunas() + " SPK Lunas", "#60C1E5"),
                            UiHelpers.createKpiCard("Laba Kotor Bersih", UiHelpers.formatRupiah(res.labaKotorBersih()),
                                    "Omzet - HPP - Komisi", "#005A9C"),
                            UiHelpers.createKpiCard("Piutang Tempo Aktif", UiHelpers.formatRupiah(res.piutangTempoAktif()),
                                    "Belum lunas keseluruhan", "#1B365D")
                    );
                    tblCommissions.setItems(FXCollections.observableArrayList(res.mechanicCommissions()));
                    tblDaily.setItems(FXCollections.observableArrayList(res.dailyBreakdown()));
                },
                err -> UiHelpers.showError("Gagal Memuat Laporan Keuangan", err.getMessage())
        );
    }
}
