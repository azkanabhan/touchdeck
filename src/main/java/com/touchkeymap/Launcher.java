package com.touchkeymap;

import javafx.application.Application;

/**
 * Non-Application launcher class so shaded/fat JARs launch JavaFX cleanly.
 */
public final class Launcher {
    public static void main(String[] args) {
        Application.launch(TouchKeymapApp.class, args);
    }
}
