package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.model.ApiModels.LoginRequest;
import com.pratamamotor.desktop.model.ApiModels.LoginResponse;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;

public class LoginView {

    private final HBox root;
    private final ApiClient apiClient;
    private final Runnable onLoginSuccess;

    public LoginView(ApiClient apiClient, Runnable onLoginSuccess) {
        this.apiClient = apiClient;
        this.onLoginSuccess = onLoginSuccess;
        this.root = buildUi();
    }

    public Parent getRoot() {
        return root;
    }

    private HBox buildUi() {
        HBox container = new HBox();
        container.setPrefSize(1040, 680);

        VBox left = new VBox(18);
        left.getStyleClass().add("login-left-hero");
        left.setPrefWidth(480);
        left.setAlignment(Pos.CENTER_LEFT);

        try (var logoStream = getClass().getResourceAsStream("/assets/logo_white_mark.png")) {
            if (logoStream != null) {
                ImageView logo = new ImageView(new Image(logoStream));
                logo.setFitWidth(72);
                logo.setPreserveRatio(true);
                left.getChildren().add(logo);
            }
        } catch (Exception ignored) {
        }

        Label brand = new Label("PRATAMA MOTOR");
        brand.setStyle("-fx-font-size: 28px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF; -fx-padding: 4 0 6 0;");

        Label tagline = new Label("Sistem Manajemen Bengkel Motor & Kasir POS Terpadu");
        tagline.setWrapText(true);
        tagline.setStyle("-fx-font-size: 15px; -fx-text-fill: #E6F6FB; -fx-line-spacing: 3px; -fx-padding: 2 0 6 0;");

        VBox featureBox = new VBox(12);
        featureBox.setPadding(new Insets(16));
        featureBox.setStyle("-fx-background-color: rgba(255,255,255,0.12); -fx-background-radius: 12;");
        featureBox.getChildren().addAll(
                heroBullet("SPK Servis & Absensi Mekanik Real-Time"),
                heroBullet("Kasir POS Dual Mode: Pelunasan SPK & Part Retail"),
                heroBullet("Kontrol Stok HPP + Piutang Tempo Pelanggan"),
                heroBullet("Laporan Laba Kotor & Komisi Mekanik Otomatis")
        );

        left.getChildren().addAll(brand, tagline, featureBox);

        VBox right = new VBox(14);
        right.getStyleClass().add("login-right-card");
        right.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(right, Priority.ALWAYS);

        Label title = new Label("Masuk ke Sistem Bengkel");
        title.getStyleClass().add("login-title");

        Label sub = new Label("Gunakan akun Karyawan, Service Advisor, Kasir, atau Owner.");
        sub.getStyleClass().add("login-subtitle");
        sub.setWrapText(true);

        Label lblUser = new Label("Username");
        lblUser.setStyle("-fx-font-weight: bold; -fx-text-fill: #1B365D;");
        TextField txtUsername = new TextField();
        txtUsername.setPromptText("Masukkan username Anda");

        Label lblPass = new Label("Password");
        lblPass.setStyle("-fx-font-weight: bold; -fx-text-fill: #1B365D;");
        PasswordField txtPassword = new PasswordField();
        txtPassword.setPromptText("Masukkan password Anda");

        Label lblFeedback = new Label();
        lblFeedback.setWrapText(true);
        lblFeedback.setStyle("-fx-text-fill: #1B365D; -fx-font-weight: 600; -fx-padding: 2 0 4 0;");

        Button btnLogin = new Button("Masuk Sekarang", LucideIcons.arrowRight(16, Color.WHITE));
        btnLogin.getStyleClass().add("btn-primary");
        btnLogin.setContentDisplay(ContentDisplay.RIGHT);
        btnLogin.setMaxWidth(Double.MAX_VALUE);
        btnLogin.setDefaultButton(true);

        Runnable doLogin = () -> {
            String u = txtUsername.getText().trim();
            String p = txtPassword.getText();
            if (u.isEmpty() || p.isEmpty()) {
                lblFeedback.setText("Username dan password wajib diisi.");
                return;
            }
            btnLogin.setDisable(true);
            btnLogin.setText("Memverifikasi...");
            lblFeedback.setText("");

            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/auth/login", new LoginRequest(u, p), LoginResponse.class),
                    res -> {
                        SessionState.startSession(res.token(), res.user());
                        onLoginSuccess.run();
                    },
                    err -> {
                        btnLogin.setDisable(false);
                        btnLogin.setText("Masuk Sekarang");
                        lblFeedback.setText(err.getMessage());
                    }
            );
        };

        btnLogin.setOnAction(e -> doLogin.run());

        right.getChildren().addAll(title, sub, new Separator(), lblUser, txtUsername, lblPass, txtPassword, lblFeedback, btnLogin);
        container.getChildren().addAll(left, right);
        return container;
    }

    private HBox heroBullet(String text) {
        HBox row = new HBox(10);
        row.setAlignment(Pos.CENTER_LEFT);
        Label lbl = new Label(text);
        lbl.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 13px; -fx-font-weight: 600;");
        lbl.setWrapText(true);
        row.getChildren().addAll(LucideIcons.checkCircle(16, Color.web("#A0E0EF")), lbl);
        return row;
    }
}
