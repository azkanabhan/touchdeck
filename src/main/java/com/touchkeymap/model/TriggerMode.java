package com.touchkeymap.model;

public enum TriggerMode {
    TAP_ONCE("Tap (Run Once)"),
    HOLD_REPEAT("Hold to Repeat"),
    TOGGLE_LOOP("Toggle Loop (Tap Start/Stop)");

    private final String displayName;

    TriggerMode(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
