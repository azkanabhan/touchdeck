package com.touchkeymap.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Profile {
    private String id = UUID.randomUUID().toString();
    private String name = "Default Profile";
    private String autoSwitchProcess = "";
    private double overlayX = 80;
    private double overlayY = 80;
    private double overlayWidth = 480;
    private double overlayHeight = 320;
    private double overlayOpacity = 0.90;
    private List<TouchButtonConfig> buttons = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getAutoSwitchProcess() { return autoSwitchProcess; }
    public void setAutoSwitchProcess(String autoSwitchProcess) {
        this.autoSwitchProcess = autoSwitchProcess == null ? "" : autoSwitchProcess;
    }

    public double getOverlayX() { return overlayX; }
    public void setOverlayX(double overlayX) { this.overlayX = overlayX; }

    public double getOverlayY() { return overlayY; }
    public void setOverlayY(double overlayY) { this.overlayY = overlayY; }

    public double getOverlayWidth() { return overlayWidth; }
    public void setOverlayWidth(double overlayWidth) { this.overlayWidth = Math.max(260, overlayWidth); }

    public double getOverlayHeight() { return overlayHeight; }
    public void setOverlayHeight(double overlayHeight) { this.overlayHeight = Math.max(180, overlayHeight); }

    public double getOverlayOpacity() { return overlayOpacity; }
    public void setOverlayOpacity(double overlayOpacity) {
        this.overlayOpacity = Math.max(0.25, Math.min(1.0, overlayOpacity));
    }

    public List<TouchButtonConfig> getButtons() { return buttons; }
    public void setButtons(List<TouchButtonConfig> buttons) {
        this.buttons = buttons == null ? new ArrayList<>() : new ArrayList<>(buttons);
    }
}
