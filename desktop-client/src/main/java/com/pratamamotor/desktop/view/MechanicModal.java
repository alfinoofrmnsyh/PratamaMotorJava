package com.pratamamotor.desktop.view;

import com.pratamamotor.desktop.model.ApiModels.MechanicDto;
import com.pratamamotor.desktop.model.ApiModels.SaveMechanicRequest;
import com.pratamamotor.desktop.service.ApiClient;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Modal dialog untuk menambah atau mengubah data mekanik bengkel.
 */
public final class MechanicModal {

    private MechanicModal() {
    }

    public static void show(ApiClient apiClient, MechanicDto existing, Runnable onSaved) {
        Dialog<Void> dialog = new Dialog<>();
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle(existing == null ? "Tambah Mekanik Baru" : "Ubah Data Mekanik");

        DialogPane pane = dialog.getDialogPane();
        String css = Objects.requireNonNull(MechanicModal.class.getResource("/css/bento-theme.css")).toExternalForm();
        pane.getStylesheets().add(css);
        pane.setStyle("-fx-background-color: #FFFFFF;");
        pane.getButtonTypes().add(ButtonType.CLOSE);
        pane.lookupButton(ButtonType.CLOSE).setVisible(false);
        pane.lookupButton(ButtonType.CLOSE).setManaged(false);

        VBox wrapper = new VBox(14);
        wrapper.setPadding(new Insets(16, 20, 14, 20));
        wrapper.setPrefWidth(460);

        HBox header = new HBox(10);
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(existing == null ? "Tambah Mekanik Bengkel" : "Edit Mekanik — " + existing.mechanicCode());
        title.getStyleClass().add("section-heading");
        header.getChildren().addAll(LucideIcons.users(18, Color.web("#005A9C")), title);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);

        TextField txtCode = new TextField(existing != null ? existing.mechanicCode() : "");
        txtCode.setPromptText("Contoh: MEK-05");

        TextField txtName = new TextField(existing != null ? existing.fullName() : "");
        txtName.setPromptText("Nama lengkap mekanik");

        ComboBox<String> cmbSpecialty = new ComboBox<>();
        cmbSpecialty.setEditable(true);
        cmbSpecialty.getItems().setAll(
                "Tune Up & Injeksi",
                "CVT & Kaki-Kaki",
                "Kelistrikan & Turun Mesin",
                "Servis Umum & Ganti Oli"
        );
        cmbSpecialty.setValue(existing != null ? existing.specialty() : "Tune Up & Injeksi");
        cmbSpecialty.setMaxWidth(Double.MAX_VALUE);

        TextField txtPhone = new TextField(existing != null ? existing.phone() : "");
        txtPhone.setPromptText("0812...");

        TextField txtCommPct = new TextField(existing != null ? existing.defaultCommissionPct().toPlainString() : "25");
        txtCommPct.setPromptText("25");

        CheckBox chkActive = new CheckBox("Mekanik Aktif");
        chkActive.setSelected(existing == null || existing.active());

        grid.add(new Label("Kode Mekanik *"), 0, 0);
        grid.add(txtCode, 1, 0);
        grid.add(new Label("Nama Lengkap *"), 0, 1);
        grid.add(txtName, 1, 1);
        grid.add(new Label("Spesialisasi *"), 0, 2);
        grid.add(cmbSpecialty, 1, 2);
        grid.add(new Label("No. Telepon"), 0, 3);
        grid.add(txtPhone, 1, 3);
        grid.add(new Label("Komisi Default (%) *"), 0, 4);
        grid.add(txtCommPct, 1, 4);
        grid.add(new Label("Status"), 0, 5);
        grid.add(chkActive, 1, 5);

        GridPane.setHgrow(txtCode, Priority.ALWAYS);
        GridPane.setHgrow(txtName, Priority.ALWAYS);
        GridPane.setHgrow(cmbSpecialty, Priority.ALWAYS);
        GridPane.setHgrow(txtPhone, Priority.ALWAYS);
        GridPane.setHgrow(txtCommPct, Priority.ALWAYS);

        Label lblError = new Label();
        lblError.setWrapText(true);
        lblError.setStyle("-fx-text-fill: #1B365D; -fx-background-color: #EBF8FC; -fx-padding: 8 10 8 10; -fx-background-radius: 8; -fx-font-weight: 600;");
        lblError.setVisible(false);
        lblError.setManaged(false);

        HBox actions = new HBox(10);
        actions.setAlignment(Pos.CENTER_RIGHT);

        Button btnCancel = new Button("Batal");
        btnCancel.getStyleClass().add("btn-outline");
        btnCancel.setOnAction(e -> dialog.close());

        Button btnSave = new Button("Simpan Mekanik", LucideIcons.check(15, Color.WHITE));
        btnSave.getStyleClass().add("btn-primary");
        btnSave.setOnAction(e -> {
            String code = txtCode.getText().trim();
            String name = txtName.getText().trim();
            String spec = cmbSpecialty.getEditor() != null && !cmbSpecialty.getEditor().getText().isBlank()
                    ? cmbSpecialty.getEditor().getText().trim()
                    : (cmbSpecialty.getValue() != null ? cmbSpecialty.getValue().trim() : "");

            if (code.isEmpty() || name.isEmpty() || spec.isEmpty()) {
                lblError.setText("Kode mekanik, nama lengkap, dan spesialisasi wajib diisi.");
                lblError.setVisible(true);
                lblError.setManaged(true);
                return;
            }

            BigDecimal commPct;
            try {
                commPct = new BigDecimal(txtCommPct.getText().trim().replace(",", ""));
                if (commPct.compareTo(BigDecimal.ZERO) < 0) throw new NumberFormatException();
            } catch (Exception ex) {
                lblError.setText("Komisi default harus berupa angka valid (>= 0).");
                lblError.setVisible(true);
                lblError.setManaged(true);
                return;
            }

            btnSave.setDisable(true);
            btnSave.setText("Menyimpan...");

            SaveMechanicRequest req = new SaveMechanicRequest(
                    existing != null ? existing.mechanicId() : null,
                    code,
                    name,
                    spec,
                    txtPhone.getText().trim(),
                    commPct,
                    chkActive.isSelected()
            );

            UiHelpers.runAsync(
                    () -> apiClient.post("/api/v1/inventory/mechanics", req, MechanicDto.class),
                    saved -> {
                        dialog.close();
                        UiHelpers.showInfo("Mekanik Tersimpan", "Data mekanik '" + saved.fullName() + "' berhasil disimpan.");
                        if (onSaved != null) onSaved.run();
                    },
                    err -> {
                        btnSave.setDisable(false);
                        btnSave.setText("Simpan Mekanik");
                        lblError.setText(err.getMessage());
                        lblError.setVisible(true);
                        lblError.setManaged(true);
                    }
            );
        });

        actions.getChildren().addAll(btnCancel, btnSave);
        wrapper.getChildren().addAll(header, new Separator(), grid, lblError, actions);
        pane.setContent(wrapper);
        dialog.showAndWait();
    }
}
