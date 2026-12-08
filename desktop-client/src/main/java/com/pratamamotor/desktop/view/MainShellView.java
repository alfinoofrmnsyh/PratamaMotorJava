package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class MainShellView {

    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private final BorderPane root = new BorderPane();
    private final ApiClient apiClient;
    private final Runnable onLogout;
    private final StackPane contentHost = new StackPane();
    private final Label lblPageTitle = new Label("Beranda Bengkel");
    private final Label lblPageMicro = new Label("PRATAMA MOTOR / ADMIN");
    private final TextField txtTCode = new TextField();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();

    private String currentViewKey = "DASHBOARD";
    private PosCashierView activePosView;

    public MainShellView(ApiClient apiClient, Runnable onLogout) {
        this.apiClient = apiClient;
        this.onLogout = onLogout;
        buildShell();
        navigateTo("DASHBOARD");
    }

    public Parent getRoot() {
        return root;
    }

    public void registerGlobalShortcuts(Scene scene) {
        scene.getAccelerators().put(
                new KeyCodeCombination(KeyCode.T, KeyCombination.CONTROL_DOWN),
                () -> {
                    txtTCode.requestFocus();
                    txtTCode.selectAll();
                }
        );
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F2), () -> {
            if (activePosView != null) {
                activePosView.focusBarcodeInput();
            }
        });
        scene.getAccelerators().put(new KeyCodeCombination(KeyCode.F12), () -> {
            if (activePosView != null) {
                activePosView.triggerCheckout();
            }
        });
    }

    private void buildShell() {
        VBox sidebar = new VBox(6);
        sidebar.getStyleClass().add("bento-sidebar");
        sidebar.setPrefWidth(242);
        sidebar.setMinWidth(242);
        sidebar.setMaxWidth(242);

        HBox brandBox = new HBox(10);
        brandBox.setAlignment(Pos.CENTER_LEFT);
        brandBox.setPadding(new Insets(2, 4, 14, 4));
        StackPane logoWrap = new StackPane();
        logoWrap.setPrefSize(38, 38);
        logoWrap.setMinSize(38, 38);
        logoWrap.setStyle("-fx-background-color: #005A9C; -fx-background-radius: 19; -fx-border-color: #A0E0EF; -fx-border-radius: 19;");
        try (var logo = getClass().getResourceAsStream("/assets/logo_white_mark.png")) {
            if (logo != null) {
                ImageView iv = new ImageView(new Image(logo));
                iv.setFitWidth(24);
                iv.setPreserveRatio(true);
                logoWrap.getChildren().add(iv);
            }
        } catch (Exception ignored) {
        }
        VBox brandTexts = new VBox(0);
        Label bTitle = new Label("PRATAMA");
        bTitle.getStyleClass().add("sidebar-brand-title");
        Label bSub = new Label("BENGKEL & SPAREPART");
        bSub.getStyleClass().add("sidebar-brand-sub");
        brandTexts.getChildren().addAll(bTitle, bSub);
        brandBox.getChildren().addAll(logoWrap, brandTexts);
        sidebar.getChildren().add(brandBox);

        var user = SessionState.getCurrentUser();

        // 7 Menu Operasional Utama (Tanpa SPK Terpisah)
        addSectionHeader(sidebar, "OPERASIONAL BENGKEL");
        addNavButton(sidebar, "DASHBOARD", "Beranda Bengkel", LucideIcons.home(17, null));
        if (SessionState.canAccessWorkshop()) {
            addNavButton(sidebar, "ATTENDANCE", "Absensi Mekanik", LucideIcons.users(17, null));
        }
        if (SessionState.canAccessPos()) {
            addNavButton(sidebar, "POS", "Kasir & Servis", LucideIcons.shoppingCart(17, null));
            addNavButton(sidebar, "HISTORY_SHIFT", "Riwayat, Piutang & Shift", LucideIcons.history(17, null));
        }

        addSectionHeader(sidebar, "STOK, MASTER & LAPORAN");
        if (SessionState.canAccessWorkshop()) {
            addNavButton(sidebar, "INBOUND", "Barang Masuk (Restock)", LucideIcons.packageBox(17, null));
        }
        addNavButton(sidebar, "MASTER", "Master Data", LucideIcons.wrench(17, null));
        if (SessionState.isAdmin()) {
            addNavButton(sidebar, "FINANCE", "Laporan Keuangan", LucideIcons.fileText(17, null));
        }

        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        VBox footerCard = new VBox(10);
        footerCard.getStyleClass().add("sidebar-footer-card");

        HBox userRow = new HBox(10);
        userRow.setAlignment(Pos.CENTER_LEFT);
        StackPane avatar = new StackPane();
        avatar.setPrefSize(32, 32);
        avatar.setMinSize(32, 32);
        avatar.setStyle("-fx-background-color: #A0E0EF; -fx-background-radius: 16;");
        Label avText = new Label(initials(user.fullName()));
        avText.setStyle("-fx-font-weight: bold; -fx-font-size: 11.5px; -fx-text-fill: #1B365D;");
        avatar.getChildren().add(avText);

        VBox uTexts = new VBox(1);
        Label pName = new Label(user.fullName());
        pName.getStyleClass().add("sidebar-profile-name");
        Label pRole = new Label(user.role());
        pRole.getStyleClass().add("sidebar-profile-role");
        uTexts.getChildren().addAll(pName, pRole);
        userRow.getChildren().addAll(avatar, uTexts);

        Button btnLogout = new Button("Keluar Akun", LucideIcons.logOut(15, Color.web("#1B365D")));
        btnLogout.getStyleClass().add("sidebar-logout-btn");
        btnLogout.setMaxWidth(Double.MAX_VALUE);
        btnLogout.setOnAction(e -> onLogout.run());

        footerCard.getChildren().addAll(userRow, btnLogout);
        sidebar.getChildren().addAll(spacer, footerCard);
        root.setLeft(sidebar);

        // Uniform Fixed-Geometry Topbar Header
        HBox topbar = new HBox(12);
        topbar.getStyleClass().add("topbar");
        topbar.setAlignment(Pos.CENTER_LEFT);
        topbar.setMinHeight(68);
        topbar.setPrefHeight(68);

        VBox titlePill = new VBox(1);
        titlePill.getStyleClass().add("topbar-title-pill");
        titlePill.setMinWidth(290);
        titlePill.setPrefWidth(290);
        titlePill.setMaxWidth(290);
        lblPageMicro.setText("PRATAMA MOTOR / " + user.role());
        lblPageMicro.getStyleClass().add("topbar-micro");
        lblPageTitle.getStyleClass().add("topbar-title");
        titlePill.getChildren().addAll(lblPageMicro, lblPageTitle);

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        txtTCode.getStyleClass().add("tcode-field");
        txtTCode.setPromptText("T-Code (Ctrl+T) mis. POS01...");
        txtTCode.setMinWidth(230);
        txtTCode.setPrefWidth(230);
        txtTCode.setMaxWidth(230);
        txtTCode.setMinHeight(38);
        txtTCode.setPrefHeight(38);
        txtTCode.setMaxHeight(38);
        txtTCode.setOnAction(e -> handleTCode(txtTCode.getText()));

        HBox onlinePill = new HBox(6);
        onlinePill.getStyleClass().add("pill-online");
        onlinePill.setAlignment(Pos.CENTER);
        onlinePill.setMinHeight(38);
        onlinePill.setPrefHeight(38);
        onlinePill.setMaxHeight(38);
        Circle onlineDot = new Circle(4, Color.web("#005A9C"));
        Label onlineText = new Label("Online");
        onlineText.setStyle("-fx-text-fill: #005A9C; -fx-font-weight: bold; -fx-font-size: 12px;");
        onlinePill.getChildren().addAll(onlineDot, onlineText);

        String todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", ID_LOCALE));
        Label datePill = new Label(todayStr);
        datePill.getStyleClass().add("pill-date");
        datePill.setAlignment(Pos.CENTER);
        datePill.setMinHeight(38);
        datePill.setPrefHeight(38);
        datePill.setMaxHeight(38);

        Button btnRefresh = new Button("Refresh", LucideIcons.refreshCw(15, Color.WHITE));
        btnRefresh.getStyleClass().addAll("btn-primary", "topbar-refresh-btn");
        btnRefresh.setAlignment(Pos.CENTER);
        btnRefresh.setMinHeight(38);
        btnRefresh.setPrefHeight(38);
        btnRefresh.setMaxHeight(38);
        btnRefresh.setOnAction(e -> navigateTo(currentViewKey));

        HBox profilePill = new HBox(8);
        profilePill.getStyleClass().add("topbar-profile-pill");
        profilePill.setAlignment(Pos.CENTER);
        profilePill.setMinWidth(195);
        profilePill.setMinHeight(38);
        profilePill.setPrefHeight(38);
        profilePill.setMaxHeight(38);
        StackPane topAvatar = new StackPane();
        topAvatar.setPrefSize(28, 28);
        topAvatar.setMinSize(28, 28);
        topAvatar.setMaxSize(28, 28);
        topAvatar.setStyle("-fx-background-color: #005A9C; -fx-background-radius: 14;");
        Label topAvTxt = new Label(initials(user.fullName()));
        topAvTxt.setStyle("-fx-font-weight: bold; -fx-font-size: 11px; -fx-text-fill: #FFFFFF;");
        topAvatar.getChildren().add(topAvTxt);
        VBox topProfTxt = new VBox(0);
        topProfTxt.setAlignment(Pos.CENTER_LEFT);
        Label tpName = new Label(user.fullName());
        tpName.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: #1B365D; -fx-padding: 0;");
        Label tpRole = new Label(user.role());
        tpRole.setStyle("-fx-font-size: 9.5px; -fx-font-weight: bold; -fx-text-fill: #005A9C; -fx-padding: 0;");
        topProfTxt.getChildren().addAll(tpName, tpRole);
        profilePill.getChildren().addAll(topAvatar, topProfTxt);

        topbar.getChildren().addAll(titlePill, topSpacer, txtTCode, onlinePill, datePill, btnRefresh, profilePill);

        VBox centerWrapper = new VBox();
        centerWrapper.getChildren().addAll(topbar, contentHost);
        VBox.setVgrow(contentHost, Priority.ALWAYS);
        contentHost.setPadding(new Insets(8, 20, 16, 20));
        root.setCenter(centerWrapper);
    }

    private void addSectionHeader(VBox sidebar, String title) {
        Label sec = new Label(title);
        sec.getStyleClass().add("sidebar-section-label");
        sidebar.getChildren().add(sec);
    }

    private void addNavButton(VBox sidebar, String viewKey, String label, Node icon) {
        Button btn = new Button(label, icon);
        btn.getStyleClass().add("nav-button");
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setOnAction(e -> navigateTo(viewKey));
        navButtons.put(viewKey, btn);
        sidebar.getChildren().add(btn);
    }

    public void navigateTo(String viewKey) {
        this.currentViewKey = viewKey;
        navButtons.forEach((key, btn) -> {
            btn.getStyleClass().remove("nav-button-active");
            if (key.equals(viewKey)) {
                btn.getStyleClass().add("nav-button-active");
            }
        });

        activePosView = null;
        Parent viewNode;
        switch (viewKey) {
            case "ATTENDANCE" -> {
                lblPageTitle.setText("Absensi Mekanik");
                viewNode = new AttendanceView(apiClient).getRoot();
            }
            case "POS" -> {
                lblPageTitle.setText("Kasir & Servis");
                activePosView = new PosCashierView(apiClient);
                viewNode = activePosView.getRoot();
            }
            case "HISTORY_SHIFT" -> {
                lblPageTitle.setText("Riwayat, Piutang & Shift");
                viewNode = new HistoryAndShiftView(apiClient).getRoot();
            }
            case "INBOUND" -> {
                lblPageTitle.setText("Barang Masuk (Restock)");
                viewNode = new InboundView(apiClient).getRoot();
            }
            case "MASTER" -> {
                lblPageTitle.setText("Master Data");
                viewNode = new MasterDataView(apiClient).getRoot();
            }
            case "FINANCE" -> {
                lblPageTitle.setText("Laporan Keuangan");
                viewNode = new FinancialReportView(apiClient).getRoot();
            }
            default -> {
                lblPageTitle.setText("Beranda Bengkel");
                viewNode = new DashboardView(apiClient, this::navigateTo).getRoot();
            }
        }
        contentHost.getChildren().setAll(viewNode);
    }

    private void handleTCode(String raw) {
        String code = raw != null ? raw.trim().toUpperCase() : "";
        if (code.isEmpty()) return;

        switch (code) {
            case "DB01" -> navigateTo("DASHBOARD");
            case "HR01" -> {
                if (!SessionState.canAccessWorkshop()) deny(code);
                else navigateTo("ATTENDANCE");
            }
            case "POS01" -> {
                if (!SessionState.canAccessPos()) deny(code);
                else navigateTo("POS");
            }
            case "FIN01" -> {
                if (!SessionState.canAccessPos()) deny(code);
                else navigateTo("HISTORY_SHIFT");
            }
            case "INB01" -> {
                if (!SessionState.canAccessWorkshop()) deny(code);
                else navigateTo("INBOUND");
            }
            case "MST01" -> navigateTo("MASTER");
            case "RPT01" -> {
                if (!SessionState.isAdmin()) deny(code);
                else navigateTo("FINANCE");
            }
            default -> UiHelpers.showError("T-Code Tidak Dikenal",
                    "Kode '" + code + "' tidak tersedia. Gunakan DB01, HR01, POS01, FIN01, INB01, MST01, atau RPT01.");
        }
        txtTCode.clear();
    }

    private void deny(String code) {
        UiHelpers.showError("Akses Ditolak", "Peran akun Anda tidak memiliki izin untuk T-Code [" + code + "].");
    }

    private static String initials(String fullName) {
        if (fullName == null || fullName.isBlank()) return "PM";
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            String clean = p.replaceAll("[^A-Za-z]", "");
            if (!clean.isEmpty()) {
                sb.append(Character.toUpperCase(clean.charAt(0)));
                if (sb.length() == 2) break;
            }
        }
        return sb.isEmpty() ? "PM" : sb.toString();
    }
}
