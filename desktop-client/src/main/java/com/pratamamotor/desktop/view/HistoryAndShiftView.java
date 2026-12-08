package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.service.ApiClient;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Halaman gabungan Riwayat Transaksi, Piutang TEMPO & Tutup Shift Kasir (FIN01)
 * dengan segmented toggle modern tanpa TabPane di menu Kasir.
 */
public class HistoryAndShiftView {

    private final VBox root = new VBox(12);
    private final StackPane contentHost = new StackPane();
    private final Button btnTabHistory = new Button("Riwayat & Piutang Tempo", LucideIcons.history(15, Color.WHITE));
    private final Button btnTabShift = new Button("Tutup Shift Kasir", LucideIcons.clock(15, Color.web("#1B365D")));

    private final ReceivablesHistoryView historyView;
    private final CashierShiftView shiftView;

    public HistoryAndShiftView(ApiClient apiClient) {
        this.historyView = new ReceivablesHistoryView(apiClient);
        this.shiftView = new CashierShiftView(apiClient);
        buildUi();
        showHistory();
    }

    public Parent getRoot() {
        return root;
    }

    private void buildUi() {
        HBox switcher = new HBox(10);
        switcher.setAlignment(Pos.CENTER_LEFT);
        switcher.setPadding(new Insets(0, 4, 2, 4));

        btnTabHistory.setOnAction(e -> showHistory());
        btnTabShift.setOnAction(e -> showShift());

        switcher.getChildren().addAll(btnTabHistory, btnTabShift);
        VBox.setVgrow(contentHost, Priority.ALWAYS);
        root.getChildren().addAll(switcher, contentHost);
    }

    private void showHistory() {
        btnTabHistory.getStyleClass().setAll("button", "btn-primary");
        btnTabHistory.setGraphic(LucideIcons.history(15, Color.WHITE));
        btnTabShift.getStyleClass().setAll("button", "btn-outline");
        btnTabShift.setGraphic(LucideIcons.clock(15, Color.web("#1B365D")));
        contentHost.getChildren().setAll(historyView.getRoot());
    }

    private void showShift() {
        btnTabShift.getStyleClass().setAll("button", "btn-primary");
        btnTabShift.setGraphic(LucideIcons.clock(15, Color.WHITE));
        btnTabHistory.getStyleClass().setAll("button", "btn-outline");
        btnTabHistory.setGraphic(LucideIcons.history(15, Color.web("#1B365D")));
        contentHost.getChildren().setAll(shiftView.getRoot());
    }
}
