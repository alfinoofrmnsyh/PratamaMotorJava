package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.model.ApiModels.PosTransactionDto;
import com.pratamamotor.desktop.service.ThermalReceiptService;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.util.Callback;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalTime;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class UiHelpers {

    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private UiHelpers() {
    }

    public static String formatRupiah(BigDecimal value) {
        BigDecimal safe = value != null ? value : BigDecimal.ZERO;
        NumberFormat nf = NumberFormat.getNumberInstance(ID_LOCALE);
        nf.setMaximumFractionDigits(0);
        return "Rp " + nf.format(safe);
    }

    public static String greetingByHour() {
        int h = LocalTime.now().getHour();
        if (h < 11) return "Selamat pagi";
        if (h < 15) return "Selamat siang";
        if (h < 18) return "Selamat sore";
        return "Selamat malam";
    }

    public static void styleDataTable(TableView<?> table) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setFixedCellSize(48);
    }

    public static <S> Callback<TableColumn<S, String>, TableCell<S, String>> codeCell() {
        return col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(item);
                    setStyle("-fx-font-family: 'Consolas', 'Segoe UI Semibold', monospace; -fx-font-weight: bold; -fx-text-fill: #1B365D;");
                    setAlignment(Pos.CENTER_LEFT);
                }
            }
        };
    }

    public static <S> Callback<TableColumn<S, String>, TableCell<S, String>> currencyCell() {
        return col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(item);
                    setStyle("-fx-font-weight: 600; -fx-text-fill: #1B365D;");
                    setAlignment(Pos.CENTER_RIGHT);
                }
            }
        };
    }

    public static <S> Callback<TableColumn<S, String>, TableCell<S, String>> statusBadgeCell() {
        return col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    Label pill = createStatusPill(item);
                    setGraphic(pill);
                    setText(null);
                    setAlignment(Pos.CENTER_LEFT);
                }
            }
        };
    }

    public static Label createStatusPill(String status) {
        String s = status != null ? status.toUpperCase() : "-";
        Label pill = new Label(s);
        String styleClass = switch (s) {
            case "MENUNGGU", "BELUM_LUNAS", "IZIN", "SAKIT" -> "pill-waiting";
            case "DIKERJAKAN", "PROSES" -> "pill-progress";
            case "SELESAI", "LUNAS", "HADIR", "AMAN" -> "pill-done";
            default -> "pill-danger";
        };
        pill.getStyleClass().add(styleClass);
        return pill;
    }

    public static VBox createKpiCard(String title, String valueText, String subText, String accentColorHex) {
        VBox card = new VBox(6);
        card.getStyleClass().add("bento-card");
        HBox.setHgrow(card, Priority.ALWAYS);

        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);
        Region dot = new Region();
        dot.setPrefSize(8, 8);
        dot.setMinSize(8, 8);
        dot.setStyle("-fx-background-color: " + accentColorHex + "; -fx-background-radius: 4;");

        Label lblTitle = new Label(title.toUpperCase());
        lblTitle.getStyleClass().add("kpi-title");
        top.getChildren().addAll(dot, lblTitle);

        Label lblVal = new Label(valueText);
        lblVal.getStyleClass().add("kpi-value");
        lblVal.setWrapText(true);

        Label lblSub = new Label(subText);
        lblSub.getStyleClass().add("kpi-sub");
        lblSub.setWrapText(true);

        card.getChildren().addAll(top, lblVal, lblSub);
        return card;
    }

    public static <T> void runAsync(Supplier<T> task, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        CompletableFuture.supplyAsync(task).whenComplete((res, err) -> Platform.runLater(() -> {
            if (err != null) {
                Throwable cause = err.getCause() != null ? err.getCause() : err;
                if (onError != null) {
                    onError.accept(cause);
                } else {
                    showError("Terjadi Kesalahan", cause.getMessage());
                }
            } else if (onSuccess != null) {
                onSuccess.accept(res);
            }
        }));
    }

    public static void showInfo(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static void showError(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public static boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, message, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(null);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }

    public static ScrollPane wrapScroll(Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setPadding(new Insets(0));
        sp.setStyle("-fx-background-color: transparent; -fx-background: #F4F9FC;");
        return sp;
    }

    public static void showReceiptDialog(ThermalReceiptService receiptService, PosTransactionDto tx) {
        String receiptText = receiptService.buildReceiptText(tx);
        Dialog<Void> dlg = new Dialog<>();
        dlg.setTitle("Struk Thermal 80mm — " + tx.invoiceNumber());
        dlg.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        String printerInfo = receiptService.hasDefaultPrinter()
                ? "Printer Default: " + receiptService.getDefaultPrinterName()
                : "Printer fisik tidak terdeteksi — gunakan Simpan Nota PDF";
        Label lblPrinter = new Label(printerInfo);
        lblPrinter.setStyle("-fx-font-size: 11.5px; -fx-font-weight: 600; -fx-text-fill: #005A9C;");

        TextArea area = new TextArea(receiptText);
        area.setEditable(false);
        area.setStyle("-fx-font-family: 'Consolas', 'Courier New', monospace; -fx-font-size: 12px;");
        area.setPrefSize(400, 440);

        Button btnPrint = new Button("Cetak Thermal 80mm", LucideIcons.printer(15, Color.WHITE));
        btnPrint.getStyleClass().add("btn-primary");
        btnPrint.setOnAction(e -> {
            try {
                boolean sent = receiptService.printThermal80mm(tx);
                if (sent) {
                    showInfo("Cetak Struk", "Struk " + tx.invoiceNumber() + " dikirim via JavaFX PrinterJob ke "
                            + receiptService.getDefaultPrinterName() + ".");
                } else {
                    Path saved = receiptService.exportReceiptPdf(tx, true);
                    showInfo("Fallback Nota PDF",
                            "Tidak ada printer thermal default di Windows.\nNota PDF disimpan & dibuka dari:\n" + saved);
                }
            } catch (Exception ex) {
                showError("Gagal Mencetak", ex.getMessage());
            }
        });

        Button btnSavePdf = new Button("Simpan Nota PDF", LucideIcons.fileText(15, Color.web("#1B365D")));
        btnSavePdf.getStyleClass().add("btn-cyan");
        btnSavePdf.setOnAction(e -> {
            try {
                Path saved = receiptService.exportReceiptPdf(tx, true);
                showInfo("Nota PDF Tersimpan", "Nota 80mm PDF disimpan dan dibuka:\n" + saved);
            } catch (Exception ex) {
                showError("Gagal Simpan PDF", ex.getMessage());
            }
        });

        HBox actions = new HBox(10, btnPrint, btnSavePdf);
        actions.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(10, lblPrinter, area, actions);
        box.setPadding(new Insets(12));
        dlg.getDialogPane().setContent(box);
        dlg.showAndWait();
    }
}
