package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.*;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Consumer;

public class DashboardView {

    private final ApiClient apiClient;
    private final Consumer<String> navigator;
    private final VBox container = new VBox(16);
    private final ScrollPane scrollRoot;

    private final HBox topKpiRow = new HBox(12);
    private final HBox spkStatusRow = new HBox(12);
    private final Canvas barCanvas = new Canvas(600, 175);
    private final Canvas donutCanvas = new Canvas(155, 155);
    private final Label lblDonutBadge = new Label("0% Selesai");
    private final VBox donutLegendBox = new VBox(8);

    // Owner Only: Alert Perubahan HPP Terbaru
    private final VBox hppAlertCard = new VBox(12);
    private final Label lblHppAlertBadge = new Label("0 Perlu Cek");
    private final TableView<HppPriceHistoryDto> tblHppAlerts = new TableView<>();

    private final TableView<SpkQueueRow> tblSpkQueue = new TableView<>();
    private final TableView<LowStockAlertRow> tblLowStock = new TableView<>();

    public DashboardView(ApiClient apiClient, Consumer<String> navigator) {
        this.apiClient = apiClient;
        this.navigator = navigator;

        buildUi();
        this.scrollRoot = UiHelpers.wrapScroll(container);
        loadDashboard();
    }

    public Parent getRoot() {
        return scrollRoot;
    }

    private void buildUi() {
        container.setPadding(new Insets(2, 4, 24, 2));

        // 1. Welcome Hero Banner (Tombol cepat langsung ke Kasir & Servis + Barang Masuk)
        StackPane heroWrapper = new StackPane();
        heroWrapper.getStyleClass().add("hero-banner");

        Pane decorPane = new Pane();
        decorPane.setMouseTransparent(true);
        Circle c1 = new Circle(110, Color.rgb(160, 224, 239, 0.14));
        c1.setCenterX(780);
        c1.setCenterY(40);
        Circle c2 = new Circle(65, Color.rgb(160, 224, 239, 0.12));
        c2.setCenterX(920);
        c2.setCenterY(85);
        Circle c3 = new Circle(42, Color.rgb(255, 255, 255, 0.10));
        c3.setCenterX(670);
        c3.setCenterY(95);
        decorPane.getChildren().addAll(c1, c2, c3);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(heroWrapper.widthProperty());
        clip.heightProperty().bind(heroWrapper.heightProperty());
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        decorPane.setClip(clip);

        HBox hero = new HBox(16);
        hero.setPadding(new Insets(20, 24, 20, 24));
        hero.setAlignment(Pos.CENTER_LEFT);

        VBox heroText = new VBox(6);
        HBox.setHgrow(heroText, Priority.ALWAYS);
        var user = SessionState.getCurrentUser();
        Label wsPill = new Label("PRATAMA MOTOR WORKSPACE  /  " + user.role());
        wsPill.getStyleClass().add("hero-workspace-pill");

        Label lblGreeting = new Label(UiHelpers.greetingByHour() + ", " + user.fullName());
        lblGreeting.getStyleClass().add("hero-greeting");

        Label lblSub = new Label("Pantau transaksi Kasir & Servis, stok sparepart, perubahan HPP supplier, dan omzet harian.");
        lblSub.getStyleClass().add("hero-subtitle");
        lblSub.setWrapText(true);
        heroText.getChildren().addAll(wsPill, lblGreeting, lblSub);

        HBox heroActions = new HBox(12);
        heroActions.setAlignment(Pos.CENTER_RIGHT);

        Button btnPos = new Button("Buka Kasir & Servis", LucideIcons.shoppingCart(16, Color.web("#1B365D")));
        btnPos.getStyleClass().add("btn-hero-aqua");
        btnPos.setDisable(!SessionState.canAccessPos());
        btnPos.setOnAction(e -> navigator.accept("POS"));

        Button btnInbound = new Button("Barang Masuk (Restock)", LucideIcons.packageBox(16, Color.web("#005A9C")));
        btnInbound.getStyleClass().add("btn-hero-white");
        btnInbound.setDisable(!SessionState.canAccessWorkshop());
        btnInbound.setOnAction(e -> navigator.accept("INBOUND"));

        heroActions.getChildren().addAll(btnPos, btnInbound);
        hero.getChildren().addAll(heroText, heroActions);
        heroWrapper.getChildren().addAll(decorPane, hero);

        // 2. Owner HPP Price Change Alerts (Khusus ADMIN)
        configureHppAlertCard();

        VBox sec1Header = sectionTitle("Ringkasan Operasional & Pendapatan",
                "Metrik transaksi harian dan kesiapan bengkel Pratama Motor");

        VBox sec2Header = sectionTitle("Status Antrean & Penyelesaian Bengkel",
                "Distribusi transaksi servis & penjualan hari ini");

        HBox chartsRow = new HBox(12);

        VBox barCard = new VBox(12);
        barCard.getStyleClass().add("bento-card");
        HBox.setHgrow(barCard, Priority.ALWAYS);
        HBox barTop = new HBox();
        barTop.setAlignment(Pos.CENTER_LEFT);
        VBox barTitles = sectionTitle("Ringkasan Progres Servis & Kesiapan Bengkel",
                "Perbandingan transaksi servis, kehadiran mekanik, dan stok minimum");
        Region bSp = new Region();
        HBox.setHgrow(bSp, Priority.ALWAYS);
        Label livePill = new Label("Live Data");
        livePill.getStyleClass().add("kpi-tag-ocean");
        barTop.getChildren().addAll(barTitles, bSp, livePill);

        StackPane barWrap = new StackPane(barCanvas);
        barWrap.widthProperty().addListener((o, a, b) -> barCanvas.setWidth(Math.max(420, b.doubleValue() - 10)));
        barCard.getChildren().addAll(barTop, barWrap);

        VBox donutCard = new VBox(12);
        donutCard.getStyleClass().add("bento-card");
        donutCard.setPrefWidth(430);
        HBox donutTop = new HBox();
        donutTop.setAlignment(Pos.CENTER_LEFT);
        VBox donutTitles = sectionTitle("Komposisi Status Servis", "Proporsi status order servis bengkel");
        Region dSp = new Region();
        HBox.setHgrow(dSp, Priority.ALWAYS);
        lblDonutBadge.getStyleClass().add("kpi-tag-cyan");
        donutTop.getChildren().addAll(donutTitles, dSp, lblDonutBadge);

        HBox donutContent = new HBox(18);
        donutContent.setAlignment(Pos.CENTER_LEFT);
        donutLegendBox.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(donutLegendBox, Priority.ALWAYS);
        donutContent.getChildren().addAll(donutCanvas, donutLegendBox);
        donutCard.getChildren().addAll(donutTop, donutContent);

        chartsRow.getChildren().addAll(barCard, donutCard);

        HBox tablesRow = new HBox(12);

        VBox queueCard = new VBox(12);
        queueCard.getStyleClass().add("bento-card");
        HBox.setHgrow(queueCard, Priority.ALWAYS);
        Label qTitle = new Label("Aktivitas Servis Hari Ini");
        qTitle.getStyleClass().add("section-heading");
        configureQueueTable();
        queueCard.getChildren().addAll(qTitle, tblSpkQueue);

        VBox lowCard = new VBox(12);
        lowCard.getStyleClass().add("bento-card");
        lowCard.setPrefWidth(465);
        Label lTitle = new Label("Peringatan Stok Minimum");
        lTitle.getStyleClass().add("section-heading");
        configureLowStockTable();
        lowCard.getChildren().addAll(lTitle, tblLowStock);

        tablesRow.getChildren().addAll(queueCard, lowCard);

        container.getChildren().addAll(
                heroWrapper,
                sec1Header, topKpiRow,
                hppAlertCard,
                sec2Header, spkStatusRow,
                chartsRow,
                tablesRow
        );
    }

    private void configureHppAlertCard() {
        hppAlertCard.getStyleClass().add("bento-card-soft-cyan");
        hppAlertCard.setVisible(false);
        hppAlertCard.setManaged(false);

        HBox head = new HBox(10);
        head.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label("Alert Perubahan HPP Terbaru (Khusus Owner)");
        title.getStyleClass().add("section-heading");
        lblHppAlertBadge.getStyleClass().add("kpi-tag-navy");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);
        Button btnOpenInbound = new Button("Lihat Semua di Barang Masuk", LucideIcons.arrowRight(14, Color.web("#005A9C")));
        btnOpenInbound.setContentDisplay(ContentDisplay.RIGHT);
        btnOpenInbound.getStyleClass().add("btn-detail-mini");
        btnOpenInbound.setOnAction(e -> navigator.accept("INBOUND"));
        head.getChildren().addAll(LucideIcons.alertTriangle(18, Color.web("#1B365D")), title, lblHppAlertBadge, sp, btnOpenInbound);

        UiHelpers.styleDataTable(tblHppAlerts);
        tblHppAlerts.setPrefHeight(195);

        TableColumn<HppPriceHistoryDto, String> cCode = new TableColumn<>("KODE");
        cCode.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partCode()));
        cCode.setCellFactory(UiHelpers.codeCell());
        cCode.setPrefWidth(90);

        TableColumn<HppPriceHistoryDto, String> cName = new TableColumn<>("SPAREPART");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partName()));
        cName.setPrefWidth(190);

        TableColumn<HppPriceHistoryDto, String> cChange = new TableColumn<>("PERUBAHAN HPP");
        cChange.setCellValueFactory(d -> new SimpleStringProperty(
                UiHelpers.formatRupiah(d.getValue().oldHpp()) + " -> " + UiHelpers.formatRupiah(d.getValue().newHpp())));
        cChange.setPrefWidth(195);

        TableColumn<HppPriceHistoryDto, String> cDiff = new TableColumn<>("SELISIH");
        cDiff.setCellValueFactory(d -> {
            var h = d.getValue();
            String sign = h.selisihHpp().compareTo(BigDecimal.ZERO) > 0 ? "+" : "";
            return new SimpleStringProperty(sign + UiHelpers.formatRupiah(h.selisihHpp()) + " (" + sign + h.selisihPersen() + "%)");
        });
        cDiff.setPrefWidth(145);

        TableColumn<HppPriceHistoryDto, String> cActor = new TableColumn<>("DIUBAH OLEH");
        cActor.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().changedBy()));
        cActor.setPrefWidth(135);

        TableColumn<HppPriceHistoryDto, Void> cAck = new TableColumn<>("AKSI OWNER");
        cAck.setPrefWidth(155);
        cAck.setCellFactory(col -> new TableCell<>() {
            private final Button btn = new Button("Tandai Sudah Dicek", LucideIcons.check(13, Color.WHITE));
            {
                btn.getStyleClass().add("btn-primary");
                btn.setStyle("-fx-min-height: 28; -fx-pref-height: 28; -fx-font-size: 11px; -fx-padding: 0 10 0 10;");
                btn.setOnAction(e -> acknowledgeHpp(getTableView().getItems().get(getIndex())));
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : btn);
                setAlignment(Pos.CENTER);
            }
        });

        tblHppAlerts.getColumns().setAll(cCode, cName, cChange, cDiff, cActor, cAck);
        hppAlertCard.getChildren().addAll(head, tblHppAlerts);
    }

    private void acknowledgeHpp(HppPriceHistoryDto item) {
        UiHelpers.runAsync(
                () -> apiClient.patch("/api/v1/hpp-history/" + item.historyId() + "/acknowledge", null, Object.class),
                ok -> loadDashboard(),
                err -> UiHelpers.showError("Gagal Verifikasi HPP", err.getMessage())
        );
    }

    private VBox sectionTitle(String title, String subtitle) {
        VBox box = new VBox(2);
        Label t = new Label(title);
        t.getStyleClass().add("section-heading");
        Label s = new Label(subtitle);
        s.getStyleClass().add("section-sub");
        box.getChildren().addAll(t, s);
        return box;
    }

    private VBox buildBentoMetricCard(
            String cardStyleClass, String headerUpper, Node iconNode, String iconBgHex,
            String mainValue, String subText, String tagText, String tagStyleClass,
            String buttonLabel, Runnable onAction
    ) {
        VBox card = new VBox(10);
        card.getStyleClass().add(cardStyleClass);
        HBox.setHgrow(card, Priority.ALWAYS);

        HBox topRow = new HBox(8);
        topRow.setAlignment(Pos.CENTER_LEFT);
        Label lblTitle = new Label(headerUpper);
        lblTitle.getStyleClass().add("kpi-title");
        Region sp = new Region();
        HBox.setHgrow(sp, Priority.ALWAYS);

        StackPane iconBadge = new StackPane(iconNode);
        iconBadge.setPrefSize(30, 30);
        iconBadge.setMinSize(30, 30);
        iconBadge.setStyle("-fx-background-color: " + iconBgHex + "; -fx-background-radius: 8;");
        topRow.getChildren().addAll(lblTitle, sp, iconBadge);

        Label lblVal = new Label(mainValue);
        lblVal.getStyleClass().add("kpi-value");

        Label lblSub = new Label(subText);
        lblSub.getStyleClass().add("kpi-sub");

        HBox bottomRow = new HBox(8);
        bottomRow.setAlignment(Pos.CENTER_LEFT);
        Label tag = new Label(tagText);
        tag.getStyleClass().add(tagStyleClass);
        Region bSp = new Region();
        HBox.setHgrow(bSp, Priority.ALWAYS);
        Button btn = new Button(buttonLabel, LucideIcons.arrowRight(13, Color.web("#005A9C")));
        btn.setContentDisplay(ContentDisplay.RIGHT);
        btn.getStyleClass().add("btn-detail-mini");
        btn.setOnAction(e -> onAction.run());
        bottomRow.getChildren().addAll(tag, bSp, btn);

        card.getChildren().addAll(topRow, lblVal, lblSub, bottomRow);
        return card;
    }

    private void configureQueueTable() {
        UiHelpers.styleDataTable(tblSpkQueue);
        tblSpkQueue.setPrefHeight(270);
        tblSpkQueue.setPlaceholder(new Label("Belum ada aktivitas servis hari ini."));

        TableColumn<SpkQueueRow, String> cNo = new TableColumn<>("NO. ORDER");
        cNo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().spkNumber()));
        cNo.setCellFactory(UiHelpers.codeCell());
        cNo.setPrefWidth(135);

        TableColumn<SpkQueueRow, String> cPlate = new TableColumn<>("NO. POLISI");
        cPlate.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().plateNumber()));
        cPlate.setCellFactory(UiHelpers.codeCell());
        cPlate.setPrefWidth(100);

        TableColumn<SpkQueueRow, String> cMech = new TableColumn<>("MEKANIK");
        cMech.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().mechanicName()));
        cMech.setPrefWidth(130);

        TableColumn<SpkQueueRow, String> cTot = new TableColumn<>("TOTAL");
        cTot.setCellValueFactory(d -> new SimpleStringProperty(UiHelpers.formatRupiah(d.getValue().grandTotal())));
        cTot.setCellFactory(UiHelpers.currencyCell());
        cTot.setPrefWidth(115);

        TableColumn<SpkQueueRow, String> cStatus = new TableColumn<>("STATUS");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status()));
        cStatus.setCellFactory(UiHelpers.statusBadgeCell());
        cStatus.setPrefWidth(105);

        tblSpkQueue.getColumns().setAll(cNo, cPlate, cMech, cTot, cStatus);
    }

    private void configureLowStockTable() {
        UiHelpers.styleDataTable(tblLowStock);
        tblLowStock.setPrefHeight(270);
        tblLowStock.setPlaceholder(new Label("Semua stok sparepart dalam kondisi aman."));

        TableColumn<LowStockAlertRow, String> cName = new TableColumn<>("NAMA SPAREPART");
        cName.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().partName()));
        cName.setPrefWidth(185);

        TableColumn<LowStockAlertRow, String> cRack = new TableColumn<>("RAK");
        cRack.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().rackLocation()));
        cRack.setCellFactory(UiHelpers.codeCell());
        cRack.setPrefWidth(65);

        TableColumn<LowStockAlertRow, String> cQty = new TableColumn<>("STOK");
        cQty.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().stockQty())));
        cQty.setPrefWidth(55);

        TableColumn<LowStockAlertRow, String> cMin = new TableColumn<>("MIN");
        cMin.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().minStockQty())));
        cMin.setPrefWidth(50);

        TableColumn<LowStockAlertRow, String> cStatus = new TableColumn<>("STATUS");
        cStatus.setCellValueFactory(d -> new SimpleStringProperty("MENIPIS"));
        cStatus.setCellFactory(UiHelpers.statusBadgeCell());
        cStatus.setPrefWidth(90);

        tblLowStock.getColumns().setAll(cName, cRack, cQty, cMin, cStatus);
    }

    private void loadDashboard() {
        UiHelpers.runAsync(
                () -> apiClient.get("/api/v1/dashboard/summary", DashboardSummaryResponse.class),
                this::renderSummary,
                err -> UiHelpers.showError("Gagal Memuat Dashboard", err.getMessage())
        );
    }

    private void renderSummary(DashboardSummaryResponse d) {
        topKpiRow.getChildren().setAll(
                buildBentoMetricCard("bento-card", "OMZET HARI INI",
                        LucideIcons.wallet(16, Color.web("#005A9C")), "#E6F3FA",
                        UiHelpers.formatRupiah(d.omzetHariIni()),
                        d.notaHariIniCount() + " nota • Jasa " + UiHelpers.formatRupiah(d.jasaHariIni()),
                        "Kasir & Servis", "kpi-tag-ocean", "Detail", () -> navigator.accept("HISTORY_SHIFT")),

                buildBentoMetricCard("bento-card", "LABA KOTOR HARI INI",
                        LucideIcons.trendingUp(16, Color.web("#005A9C")), "#E6F3FA",
                        UiHelpers.formatRupiah(d.labaKotorHariIni()),
                        "Part terjual " + UiHelpers.formatRupiah(d.partHariIni()),
                        "Margin Harian", "kpi-tag-ocean", "Detail",
                        () -> navigator.accept(SessionState.isAdmin() ? "FINANCE" : "HISTORY_SHIFT")),

                buildBentoMetricCard("bento-card-soft-cyan", "MEKANIK HADIR",
                        LucideIcons.users(16, Color.web("#1B365D")), "#A0E0EF",
                        d.mekanikHadirCount() + " / " + d.totalMekanikAktif(),
                        "Mekanik hadir di bengkel",
                        "Aktif", "kpi-tag-cyan", "Detail",
                        () -> navigator.accept(SessionState.canAccessWorkshop() ? "ATTENDANCE" : "DASHBOARD")),

                buildBentoMetricCard("bento-card-soft-aqua", "STOK MENIPIS",
                        LucideIcons.alertTriangle(16, Color.web("#1B365D")), "#60C1E5",
                        d.stokMenipisCount() + " Item",
                        "Sparepart di bawah minimum",
                        "Restock", "kpi-tag-navy", "Restock",
                        () -> navigator.accept(SessionState.canAccessWorkshop() ? "INBOUND" : "MASTER"))
        );

        // Show HPP Alert Card only for ADMIN when unacknowledged HPP changes exist
        List<HppPriceHistoryDto> hppAlerts = d.unacknowledgedHppAlerts() != null ? d.unacknowledgedHppAlerts() : List.of();
        boolean showHpp = SessionState.isAdmin() && !hppAlerts.isEmpty();
        hppAlertCard.setVisible(showHpp);
        hppAlertCard.setManaged(showHpp);
        if (showHpp) {
            lblHppAlertBadge.setText(hppAlerts.size() + " Perlu Cek");
            tblHppAlerts.setItems(FXCollections.observableArrayList(hppAlerts));
        }

        long activeCount = d.spkMenungguCount() + d.spkDikerjakanCount();
        spkStatusRow.getChildren().setAll(
                buildBentoMetricCard("bento-card", "SEDANG DISERVIS / ANTREAN",
                        LucideIcons.clock(16, Color.web("#005A9C")), "#E6F3FA",
                        String.valueOf(activeCount),
                        d.spkMenungguCount() + " Menunggu • " + d.spkDikerjakanCount() + " Dikerjakan",
                        "Proses", "kpi-tag-ocean", "Kasir & Servis",
                        () -> navigator.accept(SessionState.canAccessPos() ? "POS" : "DASHBOARD")),

                buildBentoMetricCard("bento-card-soft-cyan", "TRANSAKSI SIAP BAYAR",
                        LucideIcons.checkCircle(16, Color.web("#1B365D")), "#A0E0EF",
                        String.valueOf(d.spkSelesaiCount()),
                        "Order selesai siap checkout",
                        "Siap Bayar", "kpi-tag-cyan", "Ke Kasir",
                        () -> navigator.accept(SessionState.canAccessPos() ? "POS" : "DASHBOARD")),

                buildBentoMetricCard("bento-card-soft-aqua", "UNIT SELESAI LUNAS",
                        LucideIcons.check(16, Color.WHITE), "#005A9C",
                        String.valueOf(d.spkLunasHariIniCount()),
                        "Transaksi servis lunas hari ini",
                        "Tercatat", "kpi-tag-navy", "Riwayat",
                        () -> navigator.accept(SessionState.canAccessPos() ? "HISTORY_SHIFT" : "DASHBOARD"))
        );

        drawBarChart(d);
        drawDonutChart(d);

        tblSpkQueue.setItems(FXCollections.observableArrayList(d.activeSpkQueue()));
        tblLowStock.setItems(FXCollections.observableArrayList(d.lowStockAlerts()));
    }

    private void drawBarChart(DashboardSummaryResponse d) {
        double w = barCanvas.getWidth();
        double h = barCanvas.getHeight();
        GraphicsContext gc = barCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        String[] labels = {"Menunggu", "Dikerjakan", "Siap Bayar", "Lunas", "Mek. Hadir", "Part Menipis"};
        long[] values = {
                d.spkMenungguCount(),
                d.spkDikerjakanCount(),
                d.spkSelesaiCount(),
                d.spkLunasHariIniCount(),
                d.mekanikHadirCount(),
                d.stokMenipisCount()
        };
        Color[] colors = {
                Color.web("#A0E0EF"),
                Color.web("#005A9C"),
                Color.web("#60C1E5"),
                Color.web("#1B365D"),
                Color.web("#005A9C"),
                Color.web("#60C1E5")
        };

        long maxVal = 4;
        for (long v : values) {
            if (v > maxVal) maxVal = v;
        }

        double leftPad = 32;
        double rightPad = 14;
        double topPad = 24;
        double bottomPad = 28;
        double plotW = w - leftPad - rightPad;
        double plotH = h - topPad - bottomPad;

        gc.setFont(Font.font("Segoe UI", 10.5));
        for (int step = 0; step <= 4; step++) {
            double frac = step / 4.0;
            double y = topPad + plotH * (1.0 - frac);
            gc.setStroke(Color.web("#D7ECF5"));
            gc.setLineWidth(1);
            gc.strokeLine(leftPad, y, w - rightPad, y);

            long tickVal = Math.round(maxVal * frac);
            gc.setFill(Color.web("#4A6A8A"));
            gc.setTextAlign(TextAlignment.RIGHT);
            gc.fillText(String.valueOf(tickVal), leftPad - 8, y + 4);
        }

        double slotW = plotW / labels.length;
        double barW = Math.min(44, slotW * 0.48);

        for (int i = 0; i < labels.length; i++) {
            double cx = leftPad + slotW * (i + 0.5);
            double barH = Math.max(4, (values[i] / (double) maxVal) * plotH);
            double bx = cx - barW / 2.0;
            double by = topPad + plotH - barH;

            gc.setFill(colors[i]);
            gc.fillRoundRect(bx, by, barW, barH, 8, 8);

            gc.setFill(Color.web("#1B365D"));
            gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11.5));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.fillText(String.valueOf(values[i]), cx, by - 6);

            gc.setFill(Color.web("#4A6A8A"));
            gc.setFont(Font.font("Segoe UI", 11));
            gc.fillText(labels[i], cx, topPad + plotH + 17);
        }
    }

    private void drawDonutChart(DashboardSummaryResponse d) {
        long lunas = d.spkLunasHariIniCount();
        long siap = d.spkSelesaiCount();
        long kerja = d.spkDikerjakanCount();
        long tunggu = d.spkMenungguCount();
        long total = lunas + siap + kerja + tunggu;

        long donePct = total > 0 ? Math.round(((lunas + siap) * 100.0) / total) : 0;
        lblDonutBadge.setText(donePct + "% Selesai");

        double w = donutCanvas.getWidth();
        double h = donutCanvas.getHeight();
        GraphicsContext gc = donutCanvas.getGraphicsContext2D();
        gc.clearRect(0, 0, w, h);

        double size = Math.min(w, h) - 16;
        double ox = (w - size) / 2.0;
        double oy = (h - size) / 2.0;

        record Slice(String label, long count, Color color) {}
        List<Slice> slices = List.of(
                new Slice("Lunas", lunas, Color.web("#1B365D")),
                new Slice("Siap Bayar", siap, Color.web("#005A9C")),
                new Slice("Dikerjakan", kerja, Color.web("#60C1E5")),
                new Slice("Menunggu", tunggu, Color.web("#A0E0EF"))
        );

        if (total == 0) {
            gc.setFill(Color.web("#D7ECF5"));
            gc.fillOval(ox, oy, size, size);
        } else {
            double startAngle = 90;
            for (Slice s : slices) {
                if (s.count() <= 0) continue;
                double extent = -(s.count() * 360.0 / total);
                gc.setFill(s.color());
                gc.fillArc(ox, oy, size, size, startAngle, extent + 2.5, ArcType.ROUND);
                startAngle += extent;
            }
        }

        double holeSize = size * 0.58;
        double hx = (w - holeSize) / 2.0;
        double hy = (h - holeSize) / 2.0;
        gc.setFill(Color.WHITE);
        gc.fillOval(hx, hy, holeSize, holeSize);

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.web("#1B365D"));
        gc.setFont(Font.font("Segoe UI", FontWeight.BOLD, 20));
        gc.fillText(String.valueOf(total), w / 2.0, h / 2.0 + 3);

        gc.setFill(Color.web("#4A6A8A"));
        gc.setFont(Font.font("Segoe UI", 10.5));
        gc.fillText("Total Order", w / 2.0, h / 2.0 + 18);

        donutLegendBox.getChildren().clear();
        for (Slice s : slices) {
            long pct = total > 0 ? Math.round((s.count() * 100.0) / total) : 0;
            HBox row = new HBox(8);
            row.setAlignment(Pos.CENTER_LEFT);
            Circle dot = new Circle(4.5, s.color());
            Label lbl = new Label(s.label());
            lbl.setStyle("-fx-font-size: 12px; -fx-font-weight: 600; -fx-text-fill: #1B365D;");
            Region sp = new Region();
            HBox.setHgrow(sp, Priority.ALWAYS);
            Label val = new Label(s.count() + " (" + pct + "%)");
            val.setStyle("-fx-font-size: 11.5px; -fx-text-fill: #4A6A8A;");
            row.getChildren().addAll(dot, lbl, sp, val);
            donutLegendBox.getChildren().add(row);
        }
    }
}
