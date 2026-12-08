package com.pratamamotor.desktop;

import com.pratamamotor.desktop.config.AppConfig;
import com.pratamamotor.desktop.config.SessionState;
import com.pratamamotor.desktop.service.ApiClient;
import com.pratamamotor.desktop.view.LoginView;
import com.pratamamotor.desktop.view.MainShellView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.util.Objects;

public class PratamaMotorFxApp extends Application {

    private Stage primaryStage;
    private ApiClient apiClient;

    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        AppConfig config = AppConfig.load();
        this.apiClient = new ApiClient(config);

        stage.setTitle(config.workshopName() + " — Sistem Bengkel & POS Komersial");
        try (var iconStream = getClass().getResourceAsStream("/app-icon.png")) {
            if (iconStream != null) {
                stage.getIcons().add(new Image(iconStream));
            }
        } catch (Exception ignored) {
        }

        showLoginView();
        stage.show();
    }

    public void showLoginView() {
        SessionState.clear();
        LoginView loginView = new LoginView(apiClient, this::showMainShell);
        Scene scene = new Scene(loginView.getRoot(), 1040, 680);
        applyTheme(scene);
        primaryStage.setResizable(false);
        primaryStage.setMaximized(false);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
    }

    public void showMainShell() {
        MainShellView shell = new MainShellView(apiClient, this::showLoginView);
        Scene scene = new Scene(shell.getRoot(), 1380, 860);
        applyTheme(scene);
        shell.registerGlobalShortcuts(scene);
        primaryStage.setResizable(true);
        primaryStage.setMinWidth(1200);
        primaryStage.setMinHeight(760);
        primaryStage.setScene(scene);
        primaryStage.centerOnScreen();
        primaryStage.setMaximized(true);
    }

    private void applyTheme(Scene scene) {
        String css = Objects.requireNonNull(
                getClass().getResource("/css/bento-theme.css")
        ).toExternalForm();
        scene.getStylesheets().add(css);
    }
}
