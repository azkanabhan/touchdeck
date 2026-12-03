package com.touchkeymap.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TouchButtonConfig {
    private String id = UUID.randomUUID().toString();
    private String label = "Button";
    private String subtitle = "";
    private String colorHex = "#2563EB";
    private double x = 20;
    private double y = 20;
    private double width = 130;
    private double height = 74;
    private TriggerMode triggerMode = TriggerMode.TAP_ONCE;
    private String triggerHotkey = "";
    private ConditionConfig conditions = new ConditionConfig();
    private List<MacroStep> steps = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }

    public double getX() { return x; }
    public void setX(double x) { this.x = x; }

    public double getY() { return y; }
    public void setY(double y) { this.y = y; }

    public double getWidth() { return width; }
    public void setWidth(double width) { this.width = Math.max(60, width); }

    public double getHeight() { return height; }
    public void setHeight(double height) { this.height = Math.max(44, height); }

    public TriggerMode getTriggerMode() { return triggerMode; }
    public void setTriggerMode(TriggerMode triggerMode) { this.triggerMode = triggerMode; }

    public String getTriggerHotkey() { return triggerHotkey; }
    public void setTriggerHotkey(String triggerHotkey) {
        this.triggerHotkey = triggerHotkey == null ? "" : triggerHotkey.trim();
    }

    public ConditionConfig getConditions() { return conditions; }
    public void setConditions(ConditionConfig conditions) {
        this.conditions = conditions == null ? new ConditionConfig() : conditions;
    }

    public List<MacroStep> getSteps() { return steps; }
    public void setSteps(List<MacroStep> steps) {
        this.steps = steps == null ? new ArrayList<>() : new ArrayList<>(steps);
    }
}
