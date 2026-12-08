package com.pratamamotor.desktop;

import javafx.application.Application;

/**
 * Entry point non-Application agar kompatibel dengan jpackage dan classpath JavaFX 21.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        Application.launch(PratamaMotorFxApp.class, args);
    }
}
