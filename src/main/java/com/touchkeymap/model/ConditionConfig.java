package com.touchkeymap.model;

/**
 * Execution conditions, timing, and safety pause rules for a touch button.
 */
public class ConditionConfig {
    private String requiredProcessName = "";
    private String requiredWindowTitleContains = "";
    private boolean pauseOnWindowLost = true;
    private boolean pauseOnPhysicalMouseMove = false;
    private long cooldownMs = 150;
    private long startDelayMs = 0;
    private long loopIntervalMinMs = 250;
    private long loopIntervalMaxMs = 250;
    private int maxLoopIterations = 0; // 0 = infinite for TOGGLE_LOOP

    public String getRequiredProcessName() { return requiredProcessName; }
    public void setRequiredProcessName(String requiredProcessName) {
        this.requiredProcessName = requiredProcessName == null ? "" : requiredProcessName;
    }

    public String getRequiredWindowTitleContains() { return requiredWindowTitleContains; }
    public void setRequiredWindowTitleContains(String requiredWindowTitleContains) {
        this.requiredWindowTitleContains = requiredWindowTitleContains == null ? "" : requiredWindowTitleContains;
    }

    public boolean isPauseOnWindowLost() { return pauseOnWindowLost; }
    public void setPauseOnWindowLost(boolean pauseOnWindowLost) { this.pauseOnWindowLost = pauseOnWindowLost; }

    public boolean isPauseOnPhysicalMouseMove() { return pauseOnPhysicalMouseMove; }
    public void setPauseOnPhysicalMouseMove(boolean pauseOnPhysicalMouseMove) {
        this.pauseOnPhysicalMouseMove = pauseOnPhysicalMouseMove;
    }

    public long getCooldownMs() { return cooldownMs; }
    public void setCooldownMs(long cooldownMs) { this.cooldownMs = Math.max(0, cooldownMs); }

    public long getStartDelayMs() { return startDelayMs; }
    public void setStartDelayMs(long startDelayMs) { this.startDelayMs = Math.max(0, startDelayMs); }

    public long getLoopIntervalMinMs() { return loopIntervalMinMs; }
    public void setLoopIntervalMinMs(long loopIntervalMinMs) {
        this.loopIntervalMinMs = Math.max(10, loopIntervalMinMs);
    }

    public long getLoopIntervalMaxMs() { return loopIntervalMaxMs; }
    public void setLoopIntervalMaxMs(long loopIntervalMaxMs) {
        this.loopIntervalMaxMs = Math.max(10, loopIntervalMaxMs);
    }

    public int getMaxLoopIterations() { return maxLoopIterations; }
    public void setMaxLoopIterations(int maxLoopIterations) {
        this.maxLoopIterations = Math.max(0, maxLoopIterations);
    }
}
