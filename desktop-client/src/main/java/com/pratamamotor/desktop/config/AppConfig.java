package com.pratamamotor.desktop.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public record AppConfig(
        String apiBaseUrl,
        String workshopName,
        String workshopAddress,
        String workshopPhone,
        int receiptWidthChars
) {
    public static AppConfig load() {
        Properties props = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/config.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException ignored) {
        }

        // Izinkan override eksternal config.properties di folder kerja / sebelah .exe
        Path external = Path.of("config.properties");
        if (Files.exists(external)) {
            try (InputStream in = Files.newInputStream(external)) {
                props.load(in);
            } catch (IOException ignored) {
            }
        }

        String rawUrl = props.getProperty("api.base.url", "http://localhost:8080").trim();
        if (rawUrl.endsWith("/")) {
            rawUrl = rawUrl.substring(0, rawUrl.length() - 1);
        }
        return new AppConfig(
                rawUrl,
                props.getProperty("app.workshop.name", "Bengkel Motor Pratama Motor"),
                props.getProperty("app.workshop.address", "Jl. Raya Otomotif No. 88, Jakarta"),
                props.getProperty("app.workshop.phone", "0812-8800-4455"),
                Integer.parseInt(props.getProperty("app.printer.paper-width-chars", "42"))
        );
    }
}
