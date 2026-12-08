package com.pratamamotor.desktop.service;

import com.pratamamotor.desktop.config.AppConfig;
import com.pratamamotor.desktop.model.ApiModels.PosTransactionDto;
import com.pratamamotor.desktop.model.ApiModels.PosTransactionItemDto;
import javafx.geometry.Insets;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import java.awt.Desktop;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Layanan pembuatan, pencetakan langsung JavaFX PrinterJob (80mm / ~226pt),
 * serta ekspor Nota PDF ke Documents/PratamaMotor_Receipts/.
 */
public class ThermalReceiptService {

    public static final double PAPER_WIDTH_80MM_PT = 226.77;
    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AppConfig config;

    public ThermalReceiptService(AppConfig config) {
        this.config = config;
    }

    public boolean hasDefaultPrinter() {
        return Printer.getDefaultPrinter() != null;
    }

    public String getDefaultPrinterName() {
        Printer printer = Printer.getDefaultPrinter();
        return printer != null ? printer.getName() : "";
    }

    public String buildReceiptText(PosTransactionDto tx) {
        int width = Math.max(38, config.receiptWidthChars());
        String sep = "-".repeat(width);
        String dsep = "=".repeat(width);
        StringBuilder sb = new StringBuilder();

        sb.append(center("PRATAMA MOTOR", width)).append('\n');
        sb.append(center("Bengkel & Sparepart", width)).append('\n');
        for (String line : wrapLines(config.workshopAddress(), width)) {
            sb.append(center(line, width)).append('\n');
        }
        sb.append(center("Telp: " + config.workshopPhone(), width)).append('\n');
        sb.append(dsep).append('\n');

        sb.append("No Nota : ").append(safeStr(tx.invoiceNumber())).append('\n');
        sb.append("Tanggal : ").append(tx.transactionDate() != null ? tx.transactionDate().format(DT_FMT) : "-").append('\n');
        sb.append("Kasir   : ").append(truncate(safeStr(tx.cashierName()), width - 10)).append('\n');

        String plate = !safeStr(tx.plateNumber()).isBlank() ? tx.plateNumber().trim()
                : (!safeStr(tx.customerName()).isBlank() ? tx.customerName().trim() : "UMUM");
        sb.append("No. Pol : ").append(truncate(plate, width - 10)).append('\n');

        boolean hasService = tx.items() != null && tx.items().stream()
                .anyMatch(i -> "SERVICE".equalsIgnoreCase(i.itemType()));
        if (hasService || !safeStr(tx.mechanicName()).isBlank()) {
            String mech = !safeStr(tx.mechanicName()).isBlank() ? tx.mechanicName().trim() : "-";
            sb.append("Mekanik : ").append(truncate(mech, width - 10)).append('\n');
        }

        sb.append(sep).append('\n');

        if (tx.items() != null) {
            for (PosTransactionItemDto item : tx.items()) {
                String tag = "SERVICE".equalsIgnoreCase(item.itemType()) ? "[JASA] " : "[PART] ";
                String fullTitle = tag + safeStr(item.itemName());
                for (String titleLine : wrapLines(fullTitle, width)) {
                    sb.append(titleLine).append('\n');
                }
                String left = "  " + item.qty() + " x " + formatRp(item.unitSellingPrice());
                String right = formatRp(item.subtotal());
                sb.append(padColumns(left, right, width)).append('\n');
            }
        }

        sb.append(sep).append('\n');
        sb.append(padColumns("Subtotal", formatRp(tx.subtotalAmount()), width)).append('\n');
        if (tx.discountAmount() != null && tx.discountAmount().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(padColumns("Diskon", "-" + formatRp(tx.discountAmount()), width)).append('\n');
        }
        sb.append(padColumns("GRAND TOTAL", formatRp(tx.grandTotal()), width)).append('\n');
        sb.append(sep).append('\n');

        String method = safeStr(tx.paymentMethod()).toUpperCase();
        sb.append(padColumns("Metode Bayar", method, width)).append('\n');
        if ("CASH".equals(method)) {
            BigDecimal nominalBayar = tx.cashReceived() != null && tx.cashReceived().compareTo(BigDecimal.ZERO) > 0
                    ? tx.cashReceived() : tx.paidAmount();
            sb.append(padColumns("Nominal Bayar", formatRp(nominalBayar), width)).append('\n');
            sb.append(padColumns("Kembalian", formatRp(tx.changeAmount()), width)).append('\n');
        } else if ("TEMPO".equals(method)) {
            sb.append(padColumns("Nominal Bayar/DP", formatRp(tx.paidAmount()), width)).append('\n');
            sb.append(padColumns("Sisa Tagihan Tempo", formatRp(tx.remainingBalance()), width)).append('\n');
            if (tx.dueDate() != null) {
                sb.append(padColumns("Jatuh Tempo", tx.dueDate().toString(), width)).append('\n');
            }
        } else {
            sb.append(padColumns("Nominal Bayar", formatRp(tx.paidAmount()), width)).append('\n');
            sb.append(padColumns("Status", safeStr(tx.paymentStatus()), width)).append('\n');
        }

        sb.append(dsep).append('\n');
        sb.append(center("Terima Kasih Atas Kepercayaan Anda", width)).append('\n');
        sb.append(center("Garansi Servis 7 Hari / 500 KM", width)).append('\n');
        sb.append(center("Simpan nota ini sebagai bukti garansi", width)).append('\n');
        return sb.toString();
    }

    /**
     * Mencetak struk 80mm (~226pt) langsung ke printer default Windows melalui JavaFX PrinterJob.
     * Harus dipanggil dari JavaFX Application Thread.
     */
    public boolean printThermal80mm(PosTransactionDto tx) {
        Printer defaultPrinter = Printer.getDefaultPrinter();
        if (defaultPrinter == null) {
            return false;
        }

        PrinterJob job = PrinterJob.createPrinterJob(defaultPrinter);
        if (job == null) {
            return false;
        }

        String receiptText = buildReceiptText(tx);
        VBox receiptContainer = new VBox();
        receiptContainer.setPrefWidth(PAPER_WIDTH_80MM_PT - 16);
        receiptContainer.setMaxWidth(PAPER_WIDTH_80MM_PT - 16);
        receiptContainer.setPadding(new Insets(6, 6, 12, 6));
        receiptContainer.setStyle("-fx-background-color: #FFFFFF;");

        Text textNode = new Text(receiptText);
        textNode.setFont(Font.font("Consolas", FontWeight.NORMAL, 7.8));
        textNode.setFill(Color.BLACK);
        receiptContainer.getChildren().add(textNode);

        PageLayout pageLayout = job.getJobSettings().getPageLayout();
        if (pageLayout == null) {
            pageLayout = defaultPrinter.createPageLayout(
                    Paper.NA_LETTER, PageOrientation.PORTRAIT, Printer.MarginType.HARDWARE_MINIMUM);
        }

        boolean printed = job.printPage(pageLayout, receiptContainer);
        if (printed) {
            job.endJob();
            return true;
        }
        return false;
    }

    /**
     * Mengekspor struk 80mm ke file PDF nyata di folder Documents/PratamaMotor_Receipts/
     * tanpa memerlukan printer fisik, lalu membukanya bila openAfterSave = true.
     */
    public Path exportReceiptPdf(PosTransactionDto tx, boolean openAfterSave) throws IOException {
        Path outDir = Path.of(System.getProperty("user.home"), "Documents", "PratamaMotor_Receipts");
        Files.createDirectories(outDir);

        String safeInv = safeStr(tx.invoiceNumber()).replaceAll("[^A-Za-z0-9_-]", "_");
        if (safeInv.isBlank()) {
            safeInv = "NOTA_" + System.currentTimeMillis();
        }
        Path pdfPath = outDir.resolve("STRUK_" + safeInv + ".pdf");

        String receiptText = buildReceiptText(tx);
        List<String> lines = List.of(receiptText.split("\n"));
        byte[] pdfBytes = render80mmMonospacePdf(lines);
        Files.write(pdfPath, pdfBytes);

        if (openAfterSave) {
            openFile(pdfPath);
        }
        return pdfPath;
    }

    private void openFile(Path file) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                Desktop.getDesktop().open(file.toFile());
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            new ProcessBuilder("cmd", "/c", "start", "", file.toAbsolutePath().toString()).start();
        } catch (IOException ignored) {
        }
    }

    /**
     * Menghasilkan dokumen PDF 1.4 berukuran gulungan thermal 80mm (226.77pt lebar)
     * menggunakan Type-1 font standar Courier sehingga tajam dan valid tanpa dependensi eksternal.
     */
    private byte[] render80mmMonospacePdf(List<String> lines) throws IOException {
        double widthPt = PAPER_WIDTH_80MM_PT;
        double lineLeading = 10.5;
        double marginTop = 18.0;
        double marginBottom = 20.0;
        double heightPt = Math.max(260.0, lines.size() * lineLeading + marginTop + marginBottom);

        StringBuilder stream = new StringBuilder();
        stream.append("BT\n");
        stream.append("/F1 7.8 Tf\n");
        stream.append(String.format(Locale.US, "12 %.2f Td\n", heightPt - marginTop));
        stream.append(String.format(Locale.US, "%.2f TL\n", lineLeading));
        for (String rawLine : lines) {
            String ascii = toPrintableAscii(rawLine);
            String escaped = ascii
                    .replace("\\", "\\\\")
                    .replace("(", "\\(")
                    .replace(")", "\\)");
            stream.append("(").append(escaped).append(") Tj T*\n");
        }
        stream.append("ET\n");
        byte[] contentBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write("%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1));

        List<Integer> offsets = new ArrayList<>();

        offsets.add(out.size());
        out.write("1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

        offsets.add(out.size());
        out.write("2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

        offsets.add(out.size());
        String pageObj = String.format(Locale.US,
                "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 %.2f %.2f] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
                widthPt, heightPt);
        out.write(pageObj.getBytes(StandardCharsets.ISO_8859_1));

        offsets.add(out.size());
        out.write("4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

        offsets.add(out.size());
        String streamHeader = "5 0 obj\n<< /Length " + contentBytes.length + " >>\nstream\n";
        out.write(streamHeader.getBytes(StandardCharsets.ISO_8859_1));
        out.write(contentBytes);
        out.write("\nendstream\nendobj\n".getBytes(StandardCharsets.ISO_8859_1));

        int xrefOffset = out.size();
        out.write(("xref\n0 " + (offsets.size() + 1) + "\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write("0000000000 65535 f \n".getBytes(StandardCharsets.ISO_8859_1));
        for (int off : offsets) {
            out.write(String.format(Locale.US, "%010d 00000 n \n", off).getBytes(StandardCharsets.ISO_8859_1));
        }

        out.write(("trailer\n<< /Size " + (offsets.size() + 1) + " /Root 1 0 R >>\n").getBytes(StandardCharsets.ISO_8859_1));
        out.write(("startxref\n" + xrefOffset + "\n%%EOF\n").getBytes(StandardCharsets.ISO_8859_1));
        return out.toByteArray();
    }

    public static String formatRp(BigDecimal amount) {
        BigDecimal safe = amount != null ? amount : BigDecimal.ZERO;
        NumberFormat nf = NumberFormat.getNumberInstance(ID_LOCALE);
        nf.setMaximumFractionDigits(0);
        return "Rp " + nf.format(safe);
    }

    private static String safeStr(String s) {
        return s == null ? "" : s;
    }

    private static String toPrintableAscii(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\u2014' || c == '\u2013') {
                sb.append('-');
            } else if (c == '\u2192') {
                sb.append("->");
            } else if (c >= 32 && c <= 126) {
                sb.append(c);
            } else {
                sb.append(' ');
            }
        }
        return sb.toString();
    }

    private static List<String> wrapLines(String text, int width) {
        String clean = safeStr(text).trim();
        if (clean.isEmpty()) return List.of("");
        List<String> lines = new ArrayList<>();
        String[] words = clean.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            if (current.isEmpty()) {
                if (w.length() > width) {
                    lines.add(w.substring(0, width));
                } else {
                    current.append(w);
                }
            } else if (current.length() + 1 + w.length() <= width) {
                current.append(' ').append(w);
            } else {
                lines.add(current.toString());
                current = new StringBuilder(w.length() > width ? w.substring(0, width) : w);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private static String center(String text, int width) {
        String clean = safeStr(text);
        if (clean.length() >= width) return clean.substring(0, width);
        int pad = (width - clean.length()) / 2;
        return " ".repeat(pad) + clean;
    }

    private static String truncate(String text, int width) {
        String clean = safeStr(text);
        if (width <= 0) return "";
        return clean.length() <= width ? clean : clean.substring(0, width);
    }

    private static String padColumns(String left, String right, int width) {
        int spaces = Math.max(1, width - left.length() - right.length());
        return left + " ".repeat(spaces) + right;
    }
}
