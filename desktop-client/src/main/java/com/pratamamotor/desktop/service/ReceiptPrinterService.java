package com.pratamamotor.desktop.service;

import com.pratamamotor.desktop.config.AppConfig;

/**
 * Alias kompatibilitas yang meneruskan ke {@link ThermalReceiptService}.
 */
public class ReceiptPrinterService extends ThermalReceiptService {

    public ReceiptPrinterService(AppConfig config) {
        super(config);
    }
}
